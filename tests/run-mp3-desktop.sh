#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
trap 'rm -rf "$OUT"' EXIT HUP INT TERM
JAVA_HOME=${JAVA_HOME:-$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")}
LAME=${LAME_LIBRARY:-/usr/lib/x86_64-linux-gnu/libmp3lame.so.0}
cc -shared -fPIC -Wall -Wextra -Werror -I"$JAVA_HOME/include" -I"$JAVA_HOME/include/linux" app/src/main/cpp/mp3_jni.c "$LAME" -o "$OUT/libydmp3.so"
javac --release 17 -d "$OUT" app/src/main/java/com/yagay/ydouyin/media/Mp3Encoder.java tests/Mp3EncoderTest.java
java -Djava.library.path="$OUT" -cp "$OUT" com.yagay.ydouyin.Mp3EncoderTest "$OUT"
for channels in 1 2; do
  test "$(ffprobe -v error -select_streams a:0 -show_entries stream=codec_name -of default=nw=1:nk=1 "$OUT/test-$channels.mp3")" = mp3
  test "$(ffprobe -v error -select_streams a:0 -show_entries stream=channels -of default=nw=1:nk=1 "$OUT/test-$channels.mp3")" = "$channels"
  ffmpeg -v error -i "$OUT/test-$channels.mp3" -f null -
  echo "Actual $channels-channel MP3 verified and decoded"
done
