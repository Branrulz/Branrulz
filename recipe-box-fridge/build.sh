#!/usr/bin/env bash
# Packages the app as RecipeBox.wgt (a Tizen web app is a zip of these files).
#
# This makes an UNSIGNED package for checking the contents. Family Hub only
# installs signed packages: sign it in Tizen Studio (Tools → Certificate
# Manager, using the Samsung certificate profile from your partner account),
# or with the Tizen CLI:  tizen package -t wgt -s <your-profile> -- .
set -euo pipefail
cd "$(dirname "$0")"
rm -f RecipeBox.wgt
python3 - <<'PY'
import zipfile, os
files = ["config.xml", "index.html", "icon.png"]
for d in ("css", "js", "fonts", "licenses"):
    for root, _, names in os.walk(d):
        files += [os.path.join(root, n) for n in sorted(names)]
with zipfile.ZipFile("RecipeBox.wgt", "w", zipfile.ZIP_DEFLATED) as z:
    for f in files:
        z.write(f)
print("Wrote RecipeBox.wgt with", len(files), "files")
PY
