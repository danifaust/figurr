include_guard(GLOBAL)
include(FetchContent)

get_filename_component(FIGURR_PROJECT_ROOT "${CMAKE_CURRENT_LIST_DIR}/.." ABSOLUTE)
file(READ "${FIGURR_PROJECT_ROOT}/DEPENDENCY-SOURCES.json" FIGURR_DEPENDENCY_MANIFEST)
set(FIGURR_NATIVE_CACHE_DIR "${FIGURR_PROJECT_ROOT}/.native-deps" CACHE PATH
    "Shared cache of checksum-verified native dependency sources")

function(figurr_dependency name output)
  string(JSON version GET "${FIGURR_DEPENDENCY_MANIFEST}" "${name}" version)
  string(JSON url GET "${FIGURR_DEPENDENCY_MANIFEST}" "${name}" url)
  string(JSON sha256 GET "${FIGURR_DEPENDENCY_MANIFEST}" "${name}" sha256)
  string(SUBSTRING "${sha256}" 0 12 key)
  set(source "${FIGURR_NATIVE_CACHE_DIR}/${name}-${version}-${key}")
  set(marker "${source}/.figurr-source-sha256")

  # ARM64, x86_64 and host configurations can run concurrently. Populate once;
  # never re-extract sources while another architecture is compiling them.
  file(MAKE_DIRECTORY "${FIGURR_NATIVE_CACHE_DIR}")
  file(LOCK "${FIGURR_NATIVE_CACHE_DIR}/populate.lock" GUARD FUNCTION TIMEOUT 300)
  set(cached_sha "")
  if(EXISTS "${marker}")
    file(READ "${marker}" cached_sha)
    string(STRIP "${cached_sha}" cached_sha)
  endif()
  if(NOT cached_sha STREQUAL sha256 OR NOT EXISTS "${source}/CMakeLists.txt")
    message(STATUS "Fetching ${name} ${version} (SHA-256 verified)")
    # Keep downloader paths short enough for the Android SDK's Windows Ninja.
    FetchContent_Populate(${name}
      SUBBUILD_DIR "${FIGURR_NATIVE_CACHE_DIR}/fetch/${name}"
      BINARY_DIR "${FIGURR_NATIVE_CACHE_DIR}/unused/${name}"
      URL "${url}"
      URL_HASH "SHA256=${sha256}"
      TLS_VERIFY TRUE
      DOWNLOAD_DIR "${FIGURR_NATIVE_CACHE_DIR}/archives"
      DOWNLOAD_NAME "${name}-${version}.tar.gz"
      SOURCE_DIR "${source}"
    )
    file(WRITE "${marker}" "${sha256}\n")
  endif()
  set(${output} "${source}" PARENT_SCOPE)
endfunction()

set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
foreach(option ANIM_UTILS CWEBP DWEBP GIF2WEBP IMG2WEBP VWEBP WEBPINFO WEBPMUX EXTRAS WEBP_JS FUZZTEST)
  set(WEBP_BUILD_${option} OFF CACHE BOOL "" FORCE)
endforeach()
set(WEBP_BUILD_LIBWEBPMUX ON CACHE BOOL "" FORCE)
foreach(option BUILD_TESTING BUILD_PROGRAMS DEEP_PLC DRED OSCE)
  set(OPUS_${option} OFF CACHE BOOL "" FORCE)
endforeach()

figurr_dependency(libwebp FIGURR_WEBP_SOURCE)
figurr_dependency(opus FIGURR_OPUS_SOURCE)
add_subdirectory("${FIGURR_WEBP_SOURCE}" "${CMAKE_CURRENT_BINARY_DIR}/libwebp" EXCLUDE_FROM_ALL)
add_subdirectory("${FIGURR_OPUS_SOURCE}" "${CMAKE_CURRENT_BINARY_DIR}/opus" EXCLUDE_FROM_ALL)
