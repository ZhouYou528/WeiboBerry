"""Python 3 desktop smoke test for public Weibo mobile pages. No account.
Uses one in-memory visitor session, no saved credentials. Stops at login.
Run: python3 WeiboBerry_guest_check.py 1644114654
"""
import http.cookiejar
import json
import sys
import urllib.parse
import urllib.request

class StopAtLogin(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        target = urllib.parse.urlsplit(newurl)
        if target.scheme != 'https' or target.hostname != 'm.weibo.cn':
            raise ValueError('Redirect to ' + str(target.hostname) + ', stopping')
        return super().redirect_request(req, fp, code, msg, headers, newurl)

def main(uid):
    if not uid.isascii() or not uid.isdigit():
        raise ValueError('Expected a numeric UID')
    jar = http.cookiejar.CookieJar()
    client = urllib.request.build_opener(StopAtLogin(), urllib.request.HTTPCookieProcessor(jar))
    client.addheaders = [('User-Agent', 'WeiboBerry/0.1 (compatibility test)')]
    with client.open('https://visitor.passport.weibo.cn/visitor/genvisitor2',
                     data=b'cb=visitor_gray_callback&tid=&from=weibo', timeout=15) as response:
        response.read(65536)
    if not any(c.name == 'SUB' and c.domain == '.weibo.cn' for c in jar):
        raise ValueError('No visitor session')

    def read(path):
        with client.open('https://m.weibo.cn/api/' + path, timeout=15) as response:
            raw = response.read(1048577)
            if len(raw) > 1048576 or response.headers.get_content_type() != 'application/json':
                raise ValueError('Unexpected size or content type')
            body = json.loads(raw)
            if body.get('ok') != 1:
                raise ValueError('API did not return ok=1')
            print(path.split('?')[0], len(raw), 'bytes')
            return body['data']

    info = read('container/getIndex?containerid=100505' + uid)
    print(info['userInfo']['screen_name'])
    feed = read('container/getIndex?containerid=230413' + uid + '&page=1&count=20')
    posts = [c['mblog'] for c in feed['cards'] if c.get('mblog')]
    print('posts:', len(posts), 'text:', sum(bool(p.get('text')) for p in posts),
          'with images:', sum(bool(p.get('pics')) for p in posts))
    if posts:
        comments = read('comments/show?id=' + str(int(posts[0]['id'])) + '&page=1')
        print('comments:', len(comments.get('data') or []))

if __name__ == '__main__':
    try:
        main(sys.argv[1] if len(sys.argv) > 1 else '2803301701')
    except (OSError, ValueError, KeyError, TypeError) as exc:
        sys.exit('Stopped: ' + str(exc))
