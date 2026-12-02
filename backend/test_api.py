import json, os, pathlib, subprocess, sys, tempfile, time, unittest
from urllib.request import Request, urlopen
from urllib.error import HTTPError
BASE = 'http://127.0.0.1:18080/issues'
def call(method='GET', key=None, payload=None):
    url = BASE + ('/' + key if key else '')
    with urlopen(Request(url, data=None if payload is None else json.dumps(payload).encode(), method=method, headers={'Content-Type':'application/json'}), timeout=3) as r:
        data = r.read(); return r.status, json.loads(data) if data else None
class ApiTest(unittest.TestCase):
    def test_create_read_update_delete_and_replay(self):
        key = 'demo-1'
        item = dict(id=key,title='Crash',description='On launch',priority='HIGH',status='OPEN',createdAt=1,deleted=False)
        self.assertEqual(call('PUT',key,item)[0],204)
        self.assertEqual(call('PUT',key,item)[0],204)
        self.assertEqual(call()[1],[item])
        item['status']='CLOSED'
        self.assertEqual(call('PUT',key,item)[0],204)
        self.assertEqual(call()[1],[item])
        self.assertEqual(call('DELETE',key)[0],204)
        self.assertEqual(call('DELETE',key)[0],204)
        item['deleted']=True
        self.assertEqual(call()[1],[item])
    def test_invalid_input(self):
        with self.assertRaises(HTTPError) as err: call('PUT','bad',{'title':''})
        self.assertEqual(err.exception.code,400)
if __name__ == '__main__':
    with tempfile.TemporaryDirectory() as d:
        proc = subprocess.Popen([sys.executable,str(pathlib.Path(__file__).with_name('server.py'))],env={**os.environ,'TRACKER_PORT':'18080','TRACKER_DB':str(pathlib.Path(d)/'test.sqlite')},stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
        try:
            for i in range(50):
                try: call(); break
                except OSError: time.sleep(.1)
            if proc.poll() is not None: raise RuntimeError('Test server failed; check port 18080')
            result = unittest.main(verbosity=2,exit=False).result
            if not result.wasSuccessful(): sys.exit(1)
        finally: proc.terminate(); proc.wait()
