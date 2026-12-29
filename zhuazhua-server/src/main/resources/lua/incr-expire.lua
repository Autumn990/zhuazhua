-- 原子自增并在首次创建时设置过期时间（秒），防止 INCR 成功但进程异常导致 Key 永不过期
-- KEYS[1] = 计数 key, ARGV[1] = 过期秒数
local cnt = redis.call('INCR', KEYS[1])
if cnt == 1 then
    redis.call('EXPIRE', KEYS[1], tonumber(ARGV[1]))
end
return cnt
