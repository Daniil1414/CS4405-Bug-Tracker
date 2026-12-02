"""Local demonstration API. No auth; bind to loopback only."""
import json, sqlite3, os, re
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlparse
DB = os.environ.get('TRACKER_DB', 'issues.sqlite')
FIELDS = {'id', 'title', 'description', 'priority', 'status', 'createdAt', 'deleted'}
def connect():
    db = sqlite3.connect(DB, timeout=10)
    db.execute('CREATE TABLE IF NOT EXISTS issues (id TEXT PRIMARY KEY, payload TEXT NOT NULL)')
    return db
class Handler(BaseHTTPRequestHandler):
    def respond(self, code, payload=None):
        data = b'' if payload is None else json.dumps(payload).encode()
        self.send_response(code)
        self.send_header('Content-Type', 'application/json')
        self.send_header('Content-Length', str(len(data)))
        self.end_headers(); self.wfile.write(data)
    def issue_id(self):
        match = re.fullmatch(r'/issues/([A-Za-z0-9-]{1,80})', urlparse(self.path).path)
        return match.group(1) if match else None
    def do_GET(self):
        if urlparse(self.path).path != '/issues': return self.respond(404)
        with connect() as db:
            rows = db.execute('SELECT payload FROM issues ORDER BY id').fetchall()
        self.respond(200, [json.loads(r[0]) for r in rows])
    def do_PUT(self):
        key = self.issue_id()
        if not key: return self.respond(404)
        try:
            size = int(self.headers.get('Content-Length', '0'))
            if not 0 < size <= 100000: raise ValueError()
            item = json.loads(self.rfile.read(size))
            if set(item) != FIELDS or item['id'] != key or item['deleted'] is not False: raise ValueError()
            if not all(isinstance(item[k], str) for k in ('title','description','priority','status')): raise ValueError()
            if not item['title'].strip() or item['priority'] not in ('LOW','MEDIUM','HIGH') or item['status'] not in ('OPEN','IN_PROGRESS','CLOSED') or type(item['createdAt']) is not int: raise ValueError()
        except (ValueError, TypeError, KeyError): return self.respond(400, {'error':'Invalid issue'})
        with connect() as db:
            db.execute('INSERT OR REPLACE INTO issues VALUES (?,?)', (key,json.dumps(item)))
        self.respond(204)
    def do_DELETE(self):
        key = self.issue_id()
        if not key: return self.respond(404)
        with connect() as db:
            db.execute('BEGIN IMMEDIATE')
            row = db.execute('SELECT payload FROM issues WHERE id=?',(key,)).fetchone()
            item = json.loads(row[0]) if row else dict(id=key,title='',description='',priority='LOW',status='CLOSED',createdAt=0)
            item['deleted'] = True
            db.execute('INSERT OR REPLACE INTO issues VALUES (?,?)',(key,json.dumps(item)))
        self.respond(204)
if __name__ == '__main__':
    ThreadingHTTPServer(('127.0.0.1',int(os.environ.get('TRACKER_PORT', '8080'))), Handler).serve_forever()
