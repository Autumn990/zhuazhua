-- 互斥锁安全释放：仅当锁的持有者标识与自己一致时才删除，避免误删他人的锁
-- KEYS[1] = 锁 key, ARGV[1] = 持有者标识(UUID)
if redis.call('GET', KEYS[1]) == ARGV[1] then
    return redis.call('DEL', KEYS[1])
end
return 0