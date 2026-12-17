-- 抢购资格回滚（下单失败补偿）：幂等，只有用户确实在已购集合中才归还库存
-- KEYS[1] = 库存 key, KEYS[2] = 已购用户 Set, ARGV[1] = userId
if redis.call('SREM', KEYS[2], ARGV[1]) == 1 then
    redis.call('INCR', KEYS[1])
    return 1
end
return 0