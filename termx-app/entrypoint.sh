#!/usr/bin/env bash

if [[ ! -z "$(ls -A /certs)" ]]; then
  for f in /certs/* ; do
      echo "importing cert $f"
      keytool -import -cacerts -storepass changeit -noprompt -alias $(basename "$f") -file $f
  done
fi

# Heap dumps (-XX:HeapDumpPath=/app/logs/, see Dockerfile) are heap-sized, nothing else removes
# them, and the JVM always runs as PID 1 here, so it names every dump java_pid1.hprof and will not
# overwrite one that exists. Left alone, the first dump stays on the volume forever and every later
# OOM writes no dump at all. So move the previous dump aside under a timestamp (the next OOM can then
# write a fresh one) and keep only the newest HEAP_DUMP_KEEP (default 1) of those, so a crash loop
# can never fill the disk. HEAP_DUMP_KEEP=0 keeps none.
HEAP_DUMP_DIR=/app/logs
HEAP_DUMP_KEEP=${HEAP_DUMP_KEEP:-1}
if [[ -d "$HEAP_DUMP_DIR" ]]; then
  for dump in "$HEAP_DUMP_DIR"/java_pid*.hprof; do
    [[ -f "$dump" ]] || continue
    kept="$HEAP_DUMP_DIR/heapdump-$(date -u -r "$dump" +%Y%m%dT%H%M%SZ 2>/dev/null || date -u +%Y%m%dT%H%M%SZ)-$(basename "$dump")"
    echo "keeping previous heap dump as $kept"
    mv -f "$dump" "$kept"
  done
  ls -1t "$HEAP_DUMP_DIR"/heapdump-*.hprof 2>/dev/null | tail -n +$((HEAP_DUMP_KEEP + 1)) | while read -r old; do
    echo "removing old heap dump $old"
    rm -f "$old"
  done
fi

exec "$@"
