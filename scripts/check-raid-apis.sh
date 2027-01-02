#!/usr/bin/env bash
# Download the pinned integration fixture into the disposable GameTest directory only.
cd "$(dirname "$0")/.."
root="$PWD"
dest="$PWD/build/raidServer/mods"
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
fetch jade j3kLnyzH
fetch SzzJttH8 ynVt8gti
curse() {
    local id=$1 file=$2 hash=$3
    echo "Checking $file"
    local url="https://edge.forgecdn.net/files/${id:0:-3}/${id: -3}/${file//+/%2B}"
    if ! curl -fsSL --retry 3 "$url" -o "$file"; then
        # Same published bytes can also be available on Modrinth.
        url=$(curl -fsSL "https://api.modrinth.com/v2/version_file/$hash?algorithm=sha1" |
            jq -er --arg sha "$hash" '.files[]|select(.hashes.sha1==$sha)|.url') || return 1
        curl -fsSL --retry 3 "$url" -o "$file" || return 1
    fi
    echo "$hash  $file" | sha1sum -c -
}
curse 7587771 ritchiesprojectilelib-2.1.2-mc.1.21.1-neoforge.jar ec2e4996f8bee8714173e603e379fef8a6901765
curse 8025674 cbc_at_Neoforge_1.21.1_0.1.4c.jar c209e451ae6830dc2cc83c3b3cc9cb0490778998
curse 10469076 cbc-high-speed-fix-0.3.0-mc1.21.1.jar 8fd177716ac10c886083217b3b9f2dda5f351a93
mkdir -p "$dest"
cp create*.jar sable.jar jade.jar SzzJttH8.jar cbc*.jar ritchies*.jar "$dest/"
while read -r id file hash; do
    curse "$id" "$file" "$hash" || { echo "::warning::Missing fixture $file"; continue; }
    cp "$file" "$dest/"
done < "$root/scripts/raid-fixture.txt"
