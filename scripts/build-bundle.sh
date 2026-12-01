#!/usr/bin/env bash
set -euo pipefail

# Build a Maven Central upload bundle (JAR + sources + javadoc + POM + checksums + optional GPG .asc)
# using only standard JDK tools (javac, javadoc, jar) + python3/gpg. No Maven installation required.

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
GROUP_ID="ai.nodecode"
ARTIFACT_ID="nodecode-java"
VERSION="${1:-0.1.0}"
SIGN="${SIGN:-0}"

GROUP_PATH="${GROUP_ID//.//}"
OUT_BASE="$ROOT/dist/bundle-stage/$GROUP_PATH/$ARTIFACT_ID/$VERSION"
CLASSES="$ROOT/dist/classes"
JAVADOC="$ROOT/dist/javadoc"
BUNDLE_ZIP="$ROOT/dist/${ARTIFACT_ID}-${VERSION}-central-bundle.zip"

rm -rf "$ROOT/dist"
mkdir -p "$OUT_BASE" "$CLASSES" "$JAVADOC"

echo "[1/5] Compiling Java 17 bytecode..."
mapfile -t SOURCES < <(find "$ROOT/src/main/java" -name '*.java' | sort)
javac --release 17 -encoding UTF-8 -Xlint:all -Werror -d "$CLASSES" "${SOURCES[@]}"

echo "[2/5] Building main JAR, sources JAR, and Javadoc JAR..."
cp "$ROOT/LICENSE" "$CLASSES/META-INF/LICENSE" 2>/dev/null || { mkdir -p "$CLASSES/META-INF"; cp "$ROOT/LICENSE" "$CLASSES/META-INF/LICENSE"; }
cat > "$CLASSES/META-INF/MANIFEST.MF" <<EOF
Manifest-Version: 1.0
Implementation-Title: Nodecode Java SDK
Implementation-Version: ${VERSION}
Implementation-Vendor: Foresight Labs
Automatic-Module-Name: ai.nodecode
EOF

jar cfm "$OUT_BASE/${ARTIFACT_ID}-${VERSION}.jar" "$CLASSES/META-INF/MANIFEST.MF" -C "$CLASSES" ai -C "$CLASSES" META-INF/LICENSE
jar cf "$OUT_BASE/${ARTIFACT_ID}-${VERSION}-sources.jar" -C "$ROOT/src/main/java" ai -C "$ROOT" LICENSE

javadoc -encoding UTF-8 -charset UTF-8 -docencoding UTF-8 -Xdoclint:all \
  --release 17 -d "$JAVADOC" "${SOURCES[@]}"
jar cf "$OUT_BASE/${ARTIFACT_ID}-${VERSION}-javadoc.jar" -C "$JAVADOC" .

echo "[3/5] Copying POM..."
cp "$ROOT/pom.xml" "$OUT_BASE/${ARTIFACT_ID}-${VERSION}.pom"

echo "[4/5] Generating MD5 and SHA1 checksums..."
for f in \
  "${ARTIFACT_ID}-${VERSION}.jar" \
  "${ARTIFACT_ID}-${VERSION}-sources.jar" \
  "${ARTIFACT_ID}-${VERSION}-javadoc.jar" \
  "${ARTIFACT_ID}-${VERSION}.pom"; do
  md5sum "$OUT_BASE/$f" | awk '{print $1}' > "$OUT_BASE/$f.md5"
  sha1sum "$OUT_BASE/$f" | awk '{print $1}' > "$OUT_BASE/$f.sha1"
done

if [ "$SIGN" = "1" ]; then
  echo "[4b/5] Signing artifacts with GPG..."
  GPG_ARGS=(--armor --detach-sign --batch --yes)
  if [ -n "${GPG_KEY_ID:-}" ]; then
    GPG_ARGS+=(--local-user "$GPG_KEY_ID")
  fi
  if [ -n "${GPG_PASSPHRASE:-}" ]; then
    GPG_ARGS+=(--pinentry-mode loopback --passphrase "$GPG_PASSPHRASE")
  fi
  for f in \
    "${ARTIFACT_ID}-${VERSION}.jar" \
    "${ARTIFACT_ID}-${VERSION}-sources.jar" \
    "${ARTIFACT_ID}-${VERSION}-javadoc.jar" \
    "${ARTIFACT_ID}-${VERSION}.pom"; do
    gpg "${GPG_ARGS[@]}" "$OUT_BASE/$f"
  done
fi

echo "[5/5] Creating bundle ZIP at $BUNDLE_ZIP..."
(cd "$ROOT/dist/bundle-stage" && python3 -c '
import os, sys, zipfile
out = sys.argv[1]
with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as zf:
    for dp, _, files in os.walk("."):
        for fn in sorted(files):
            p = os.path.join(dp, fn)
            zf.write(p, os.path.relpath(p, "."))
' "$BUNDLE_ZIP")

echo "Bundle ready: $BUNDLE_ZIP"
ls -la "$OUT_BASE"
