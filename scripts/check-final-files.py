"""Verify multipart validation on a disposable, seeded local acceptance instance."""
import io
import json
import os
from pathlib import Path
from urllib.parse import urlparse

import requests
from PIL import Image

root = Path(__file__).resolve().parents[1]
base = os.environ.get('API_BASE_URL', 'http://127.0.0.1:18090')
if urlparse(base).hostname not in {'localhost', '127.0.0.1'}:
    raise SystemExit('Use a local test instance.')
client = requests.Session()
client.trust_env = False
login = client.post(base + '/api/auth/login', json={'username': 'demo_provider', 'password': os.environ['DEMO_PASSWORD']}, timeout=10)
login.raise_for_status()
client.headers['Authorization'] = 'Bearer ' + login.json()['data']['accessToken']
proof = []
def upload(name, data, expected):
    response = client.post(base + '/api/files', data={'intendedPurpose': 'ARTWORK_PROMO'}, files={'file': (name, data, 'image/png')}, timeout=20)
    result = response.json()
    proof.append({'name': name, 'bytes': len(data), 'expected': expected, 'http': response.status_code, 'code': result['code']})
    assert response.status_code == expected, proof[-1]

for fmt in ('PNG', 'JPEG', 'WEBP'):
    blob = io.BytesIO()
    Image.new('RGB', (24, 24), '#4a6354').save(blob, format=fmt)
    upload('sample.' + fmt.lower(), blob.getvalue(), 200)
upload('pretend.png', b'<script>invalid image</script>', 400)
upload('empty.png', b'', 400)
upload('oversized.png', b'x' * (10 * 1024 * 1024 + 1), 400)
(root / 'docs/api-test/final/files.json').write_text(json.dumps(proof, ensure_ascii=False, indent=2), encoding='utf8')
print(len(proof), 'uploads checked')

