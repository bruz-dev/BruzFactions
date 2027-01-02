#!/usr/bin/env bash
# Inspect released optional mods without installing or executing them.
set -euo pipefail
temp=$(mktemp -d)
trap 'rm -rf "$temp"' EXIT
cd "$temp"
fetch() {
    local project=$1 version=$2
    curl -fsSL --retry 3 "https://api.modrinth.com/v2/project/$project/version/$version" > version.json
    local url hash
    url=$(jq -r '.files[]|select(.primary)|.url' version.json)
    hash=$(jq -r '.files[]|select(.primary)|.hashes.sha512' version.json)
    curl -fsSL --retry 3 "$url" -o "$project.jar"
    echo "$hash  $project.jar" | sha512sum -c -
}
fetch create-aeronautics demX2roU
unzip -q -j create-aeronautics.jar '*.jar'
javap -classpath '*' -p -c dev.simulated_team.simulated.util.SimAssemblyHelper > sim.txt
grep -F 'assembleFromSingleBlock(' sim.txt
grep -F 'disassembleSubLevel(' sim.txt
grep -F 'SubLevelAssemblyHelper.moveBlocks:' sim.txt
grep -F 'SubLevelAssemblyHelper.assembleBlocks:' sim.txt
test "$(grep -c 'Method disassembleAndAddCreateContraptions:' sim.txt)" -ge 2
fetch create UjX6dr61
fetch sable vmXpTRHT
fetch create-big-cannons bOiDu0LS
for file in *.jar; do
    echo "$file"
    unzip -p "$file" META-INF/neoforge.mods.toml 2>/dev/null | grep -E '(modId|versionRange|type) *=' || true
done
for mod in ritchies-projectile-library veil tacz-1.21.1 timeless-and-classics-zero; do
    curl -fsSL --retry 2 "https://api.modrinth.com/v2/project/$mod/version?loaders=%5B%22neoforge%22%5D&game_versions=%5B%221.21.1%22%5D" | jq -r '.[:8][]|[.project_id,.id,.version_number]|@tsv' || true
done
