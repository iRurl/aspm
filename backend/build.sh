#!/usr/bin/env bash
# 编译反编译/二开源码并基于原发行 JAR 重新打包（保留 Spring Boot loader 与 BOOT-INF/lib）。
# 额外第三方依赖放在 lib/*.jar，会加入编译 classpath 并打入 BOOT-INF/lib（同步更新 classpath.idx）。
# 用法：JAVA_HOME=/path/to/jdk17 ./build.sh
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SRC_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
JAVA_SRC="$SRC_DIR/src/main/java"
RES_SRC="$SRC_DIR/src/main/resources"
LIB_SRC="$SRC_DIR/lib"
ORIG_JAR="${ORIG_JAR:-$ROOT/buque-0.1.8/backend/vuln-platform.jar}"
OUT_JAR="${OUT_JAR:-$SRC_DIR/dist/vuln-platform.jar}"
BUILD_DIR="${BUILD_DIR:-$SRC_DIR/build}"

if [ ! -f "$ORIG_JAR" ]; then
  echo "找不到原始 JAR：$ORIG_JAR" >&2
  exit 1
fi

if [ -n "${JAVA_HOME:-}" ] && [ -x "${JAVA_HOME:-}/bin/javac" ]; then
  JAVAC="$JAVA_HOME/bin/javac"
elif command -v javac >/dev/null 2>&1; then
  JAVAC="$(command -v javac)"
else
  echo "需要 JDK 17（javac）。请设置 JAVA_HOME 或安装 JDK 17。" >&2
  exit 1
fi

rm -rf "$BUILD_DIR"
mkdir -p "$BUILD_DIR/classes" "$BUILD_DIR/libs" "$(dirname "$OUT_JAR")"

# 从原 JAR 的 BOOT-INF/lib 提取依赖，并叠加 lib/*.jar 供 javac 使用
python3 - "$ORIG_JAR" "$BUILD_DIR/libs" "$LIB_SRC" <<'PY'
import os, sys, glob, shutil, zipfile
orig, libs, lib_src = sys.argv[1], sys.argv[2], sys.argv[3]
n = 0
with zipfile.ZipFile(orig) as z:
    for name in z.namelist():
        if name.startswith('BOOT-INF/lib/') and name.endswith('.jar'):
            with open(os.path.join(libs, os.path.basename(name)), 'wb') as f:
                f.write(z.read(name))
            n += 1
extra = 0
if os.path.isdir(lib_src):
    for p in sorted(glob.glob(os.path.join(lib_src, '*.jar'))):
        shutil.copyfile(p, os.path.join(libs, os.path.basename(p)))
        extra += 1
print('extracted dependency jars:', n, '| extra lib jars:', extra)
PY

find "$JAVA_SRC" -name '*.java' > "$BUILD_DIR/sources.txt"
echo "compiling $(wc -l < "$BUILD_DIR/sources.txt") java files..."
"$JAVAC" -proc:none -nowarn -parameters -encoding UTF-8 -Xmaxerrs 100 \
  -cp "$BUILD_DIR/libs/*" -d "$BUILD_DIR/classes" @"$BUILD_DIR/sources.txt"

# 重新打包
python3 - "$ORIG_JAR" "$BUILD_DIR/classes" "$RES_SRC" "$LIB_SRC" "$OUT_JAR" <<'PY'
import os, sys, zipfile

orig, classes_dir, res_dir, lib_dir, out = sys.argv[1:6]

def walk_files(base):
    for dp, dn, fn in os.walk(base):
        for f in fn:
            p = os.path.join(dp, f)
            yield os.path.relpath(p, base).replace(os.sep, '/'), p

new_classes = sorted(walk_files(classes_dir))
resources = sorted(walk_files(res_dir)) if os.path.isdir(res_dir) else []
res_map = {rel: p for rel, p in resources}
extra_libs = {}
if os.path.isdir(lib_dir):
    for fn in sorted(os.listdir(lib_dir)):
        if fn.endswith('.jar'):
            extra_libs['BOOT-INF/lib/' + fn] = os.path.join(lib_dir, fn)
extra_names = set(extra_libs.keys())

tmp = out + '.tmp'
with zipfile.ZipFile(orig) as zin, zipfile.ZipFile(tmp, 'w') as zout:
    kept = skipped_cls = skipped_res = skipped_lib = 0
    for info in zin.infolist():
        name = info.filename
        if name.startswith('BOOT-INF/classes/') and name.endswith('.class'):
            skipped_cls += 1
            continue
        if name.startswith('BOOT-INF/classes/') and name[len('BOOT-INF/classes/'):] in res_map:
            skipped_res += 1
            continue
        if name in extra_names:
            skipped_lib += 1
            continue
        if name == 'BOOT-INF/classpath.idx' and extra_names:
            idx_text = zin.read(name).decode('utf-8')
            for k in sorted(extra_names):
                entry = '- "%s"' % k
                if entry not in idx_text:
                    if not idx_text.endswith('\n'):
                        idx_text += '\n'
                    idx_text += entry + '\n'
            data = idx_text.encode('utf-8')
        else:
            data = zin.read(name)
        zi = zipfile.ZipInfo(name, date_time=info.date_time)
        zi.compress_type = info.compress_type
        zi.external_attr = info.external_attr
        zout.writestr(zi, data)
        kept += 1
    for rel, path in new_classes:
        with open(path, 'rb') as f:
            data = f.read()
        zi = zipfile.ZipInfo('BOOT-INF/classes/' + rel, date_time=(2026, 1, 1, 0, 0, 0))
        zi.compress_type = zipfile.ZIP_DEFLATED
        zout.writestr(zi, data)
    for rel, path in resources:
        with open(path, 'rb') as f:
            data = f.read()
        zi = zipfile.ZipInfo('BOOT-INF/classes/' + rel, date_time=(2026, 1, 1, 0, 0, 0))
        zi.compress_type = zipfile.ZIP_DEFLATED
        zout.writestr(zi, data)
    for k, path in extra_libs.items():
        with open(path, 'rb') as f:
            data = f.read()
        zi = zipfile.ZipInfo(k, date_time=(2026, 1, 1, 0, 0, 0))
        zi.compress_type = zipfile.ZIP_STORED  # nested jars in Spring Boot fat jar must be STORED
        zout.writestr(zi, data)

os.replace(tmp, out)
print('repacked:', out)
print('  original entries kept:', kept, '| replaced classes:', skipped_cls,
      '| new class files:', len(new_classes), '| resources overlaid:', len(resources),
      '| extra libs added:', len(extra_libs))
PY

ls -lh "$OUT_JAR"
