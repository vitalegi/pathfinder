#!/bin/sh
# Verifica che gli script eseguiti da Linux (shell e wrapper Maven) siano estratti con fine riga LF su ogni sistema.
# Con CRLF (checkout su Windows con core.autocrlf=true) la shebang diventa "#!/bin/sh\r" e il container fallisce con
# "exec ...: no such file or directory". La regola sta in .gitattributes.
set -eu
cd "$(git rev-parse --show-toplevel)"

failed=0
files=$(git ls-files '*.sh' 'mvnw' '*/mvnw')
[ -n "$files" ] || { echo "nessuno script trovato"; exit 1; }
for f in $files; do
  eol=$(git check-attr eol -- "$f" | sed 's/.*: //')
  if [ "$eol" != "lf" ]; then
    echo "KO $f: eol=$eol (atteso lf)"
    failed=1
  fi
done
[ "$failed" -eq 0 ] && echo "OK: $(echo "$files" | wc -l) script con eol=lf"
exit "$failed"
