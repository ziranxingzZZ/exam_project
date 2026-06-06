"""完全清理限流状态"""
import redis
r = redis.Redis(host='localhost', port=16379)
patterns = ['rate_limit*', 'login:*', 'token:*', '*lock*', '*attempt*', 'throttle*']
total = 0
for p in patterns:
    keys = r.keys(p)
    for k in keys:
        r.delete(k)
    total += len(keys)
    print(f'{p}: {len(keys)} keys deleted')
print(f'Total: {total}')

# Verify rate limit keys
remaining = r.keys('rate_limit*')
print(f'Remaining rate_limit keys: {len(remaining)}')
for k in remaining:
    print(f'  {k}: {r.get(k)}')
