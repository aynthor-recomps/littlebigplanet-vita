#!/bin/bash
# SPIRV-Tools' optimizer for Android (Apache-2.0; the NDK carries its source), into $ATIV_ANDROID_SPIRV_OPT or the folder
# spirv-opt-android beside $ATIV_ANDROID_TOOLCHAIN: runtime/build.py links it when it's there (spv_opt.cpp, here).
#   ANDROID_NDK_HOME=... ATIV_ANDROID_TOOLCHAIN=... ./build-spirv-opt.sh
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
NDK=${ANDROID_NDK_HOME:?set ANDROID_NDK_HOME}
D=${ATIV_ANDROID_SPIRV_OPT:-$(dirname "${ATIV_ANDROID_TOOLCHAIN:?set ATIV_ANDROID_TOOLCHAIN}")/spirv-opt-android}
ST=$NDK/sources/third_party/shaderc/third_party/spirv-tools
mkdir -p "$D/jni" "$D/lib"; cp "$HERE/spv_opt.cpp" "$D/jni/"
cat > "$D/jni/Android.mk" <<MK
JNI := \$(call my-dir)
include $ST/Android.mk
include \$(CLEAR_VARS)
LOCAL_MODULE := spvopt_all
LOCAL_SRC_FILES := \$(JNI)/spv_opt.cpp
LOCAL_C_INCLUDES := $ST/include
LOCAL_STATIC_LIBRARIES := SPIRV-Tools-opt SPIRV-Tools
include \$(BUILD_SHARED_LIBRARY)
MK
"$NDK/ndk-build" -j"${JOBS:-$(sysctl -n hw.ncpu 2>/dev/null || nproc)}" NDK_PROJECT_PATH="$D" APP_BUILD_SCRIPT="$D/jni/Android.mk" \
  APP_ABI=arm64-v8a APP_PLATFORM=android-26 APP_STL=c++_shared APP_OPTIM=release APP_CPPFLAGS="-std=c++17 -fPIC -O2 -fvisibility=hidden"
AR=$(echo "$NDK"/toolchains/llvm/prebuilt/*/bin/llvm-ar)
rm -f "$D/lib/libspvopt.a"
find "$D/obj" -name '*.o' -print0 | xargs -0 "$AR" qc "$D/lib/libspvopt.a"; "$AR" s "$D/lib/libspvopt.a"
echo "SPIRV-Tools' optimizer -> $D/lib/libspvopt.a"
