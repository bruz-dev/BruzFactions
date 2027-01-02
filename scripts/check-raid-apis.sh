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
ls -1
for jar in *.jar; do
    jar tf "$jar" | grep -E '(Assembly|Disassembl|Assembler).*class$' || true
done
javap -classpath '*' -p dev.simulated_team.simulated.util.SimAssemblyHelper
javap -classpath '*' -c -p dev.simulated_team.simulated.util.SimAssemblyHelper | grep -E 'public static|invoke.*(Transform|Assembly|Disassembl|moveBlocks|addSplit|BlockPos|[Cc]ontraption|removeSubLevel)|astore +[0-9]+$'
javap -classpath '*' -p dev.simulated_team.simulated.util.assembly.SimAssemblyException
javap -classpath '*' -p dev.simulated_team.simulated.util.assembly.SimAssemblyContraption
javap -classpath '*' -p dev.simulated_team.simulated.content.blocks.physics_assembler.PhysicsAssemblerBlockEntity
