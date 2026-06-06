"""清理 redis 中的限流/锁屏 key"""
import redis
r = redis.Redis(host='localhost', port=16379)
for pat in ['*login*', '*rate*', '*lock*', '*attempt*', 'throttle*', '*auth*']:
    keys = r.keys(pat)
    print(f'{pat}: {len(keys)} keys')
    for k in keys:
        r.delete(k)
print('cleared')
