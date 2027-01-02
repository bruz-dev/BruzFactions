"""Add server content mods to the disposable integration fixture. No production world access."""
import concurrent.futures
import hashlib
import json
from pathlib import Path
import urllib.parse
import urllib.request

ROOT = Path(__file__).resolve().parents[1]
MODS = ROOT / "build/raidServer/mods"


def download(url):
    req = urllib.request.Request(url, headers={"User-Agent": "bruz-dev/BruzFactions-integration-tests"})
    with urllib.request.urlopen(req, timeout=60) as response:
        return response.read()


def install(line):
    number, checksum, filename = line.split(maxsplit=2)
    assert Path(filename).name == filename and filename.endswith(".jar")
    path = f"{number[:-3]}/{int(number[-3:])}/{urllib.parse.quote(filename)}"
    try:
        data = download("https://edge.forgecdn.net/files/" + path)
    except OSError:
        metadata = json.loads(download("https://api.modrinth.com/v2/version_file/" + checksum))
        url = next(f["url"] for f in metadata["files"] if f["hashes"]["sha1"] == checksum)
        data = download(url)
    if hashlib.sha1(data).hexdigest() != checksum:
        raise ValueError(f"Unexpected file contents for {filename}")
    (MODS / filename).write_bytes(data)
    return filename


if __name__ == "__main__":
    if not (MODS / "create.jar").exists():
        raise SystemExit("Run bash scripts/check-raid-apis.sh first")
    lines = (ROOT / "scripts/raid-extended.txt").read_text().splitlines()
    with concurrent.futures.ThreadPoolExecutor(max_workers=4) as pool:
        futures = {pool.submit(install, line): line for line in lines}
        for result in concurrent.futures.as_completed(futures):
            if result.exception():
                print(f"::warning::Unavailable {futures[result]} - {result.exception()}")
            else:
                print("Verified", result.result())
