"""Test Judge0 direct submission"""
import json
import base64
import urllib.request
import urllib.error

# Java code
code = 'public class Main { public static void main(String[] a) { System.out.println("hi"); } }'
b64 = base64.b64encode(code.encode('utf-8')).decode('ascii')

body = json.dumps({
    'source_code': b64,
    'language_id': 62,
    'stdin': b64,
    'cpu_time_limit': 5,
    'memory_limit': 128000
})

req = urllib.request.Request(
    'http://localhost:2358/submissions?base64_encoded=true&wait=false',
    data=body.encode('utf-8'),
    method='POST',
    headers={'Content-Type': 'application/json'}
)

try:
    resp = urllib.request.urlopen(req, timeout=10)
    print(f"Status: {resp.status}")
    print(f"Response: {resp.read().decode('utf-8')}")
except urllib.error.HTTPError as e:
    print(f"HTTP Error {e.code}: {e.read().decode('utf-8')}")
except Exception as e:
    print(f"Error: {e}")
