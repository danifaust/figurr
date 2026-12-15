import io
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
from urllib.error import HTTPError, URLError

import publish_internal as play


class PublisherTest(unittest.TestCase):
    def setUp(self):
        output = patch('sys.stdout', new_callable=io.StringIO)
        output.start()
        self.addCleanup(output.stop)

    def test_access_check_is_read_only_and_bound_to_figurr(self):
        with patch.object(play, 'play_request', return_value={'releases': []}) as request:
            play.check_access('test-token')
        self.assertEqual(request.call_args.args, ('test-token', 'GET', '/androidpublisher/v3/applications/com.danifaust.figurr/tracks/internal/releases'))
        self.assertEqual(request.call_count, 1)

    def publish(self, responses):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        bundle = Path(directory.name) / 'test.aab'
        bundle.write_bytes(b'synthetic test fixture')
        request = patch.object(play, 'play_request', side_effect=responses)
        return bundle, request

    def test_success_commits_only_internal_with_localized_notes(self):
        bundle, mock = self.publish([{'id': 'edit'}, {'releases': []}, {'versionCode': 18}, {}, {}])
        notes = play.localized_notes()
        with mock as request:
            play.publish('test-token', bundle, notes)
        self.assertEqual([c.args[1] for c in request.call_args_list], ['POST', 'GET', 'POST', 'PUT', 'POST'])
        update = request.call_args_list[3]
        self.assertTrue(update.args[2].endswith('/tracks/internal'))
        self.assertEqual(update.kwargs['payload']['track'], 'internal')
        release = update.kwargs['payload']['releases'][0]
        self.assertEqual(release['versionCodes'], ['18'])
        self.assertEqual(release['status'], 'completed')
        self.assertEqual(release['releaseNotes'], notes)
        self.assertTrue(request.call_args.args[2].endswith(
            ':commit?changesNotSentForReview=true&changesInReviewBehavior=ERROR_IF_IN_REVIEW'
        ))

    def test_failed_upload_deletes_uncommitted_edit(self):
        bundle, mock = self.publish([{'id': 'edit'}, {}, play.PlayError('upload failed'), {}])
        with mock as request, self.assertRaises(play.PlayError):
            play.publish('test-token', bundle, [])
        self.assertEqual(request.call_args.args[1], 'DELETE')
        self.assertFalse(any(':commit?' in c.args[2] for c in request.call_args_list))

    def test_reused_code_is_not_committed(self):
        bundle, mock = self.publish([{'id': 'edit'}, {'releases': [{'versionCodes': ['18']}]}, {'versionCode': 18}, {}])
        with mock as request, self.assertRaisesRegex(play.PlayError, 'must exceed'):
            play.publish('test-token', bundle, [])
        self.assertEqual(request.call_args.args[1], 'DELETE')
        self.assertFalse(any(c.args[1] == 'PUT' for c in request.call_args_list))

    def test_uncertain_commit_is_neither_retried_nor_deleted(self):
        bundle, mock = self.publish([{'id': 'edit'}, {}, {'versionCode': 18}, {}, play.PlayError('uncertain')])
        with mock as request, self.assertRaises(play.PlayError):
            play.publish('test-token', bundle, [])
        self.assertEqual(sum(':commit?' in c.args[2] for c in request.call_args_list), 1)
        self.assertFalse(any(c.args[1] == 'DELETE' for c in request.call_args_list))

    def test_release_notes_include_three_languages_and_override_only_portuguese(self):
        notes = play.localized_notes('Notas da versão')
        self.assertEqual([n['language'] for n in notes], ['pt-BR', 'en-US', 'es-ES'])
        self.assertEqual(notes[0]['text'], 'Notas da versão')
        self.assertTrue(all(0 < len(n['text']) <= 500 for n in notes))
        with self.assertRaises(play.PlayError):
            play.localized_notes('x' * 501)

    def test_http_error_does_not_expose_token(self):
        token = 'synthetic-sensitive-token'
        body = io.BytesIO(json.dumps({'error': {'message': 'Invalid ' + token}}).encode())
        failure = HTTPError('https://androidpublisher.googleapis.com', 401, 'Unauthorized', {}, body)
        with patch.object(play, 'urlopen', side_effect=failure), self.assertRaises(play.PlayError) as caught:
            play.play_request(token, 'GET', play.APPLICATION)
        self.assertNotIn(token, str(caught.exception))
        self.assertIn('[redacted]', str(caught.exception))

    def test_network_failure_requires_console_check_without_retry(self):
        with patch.object(play, 'urlopen', side_effect=URLError('offline')) as request, self.assertRaises(play.PlayError) as caught:
            play.play_request('test-token', 'POST', play.EDITS, payload={})
        self.assertEqual(request.call_count, 1)
        self.assertIn('Check the Play Console before retrying', str(caught.exception))


if __name__ == '__main__':
    unittest.main()
