-- 公益物资抢购：活动状态校验 + 活动时间校验 + 一人一份限购校验 + 库存校验 + 扣减库存 + 记录已购用户，整体原子执行
-- KEYS[1] = flash:stock:{activityId}  库存(String)
-- KEYS[2] = flash:users:{activityId}  已购用户(Set)
-- KEYS[3] = flash:info:{activityId}   活动信息(Hash: start/end 毫秒时间戳, status 活动状态)
-- ARGV[1] = userId, ARGV[2] = 当前毫秒时间戳
-- 返回: 0 成功; 1 已售罄; 2 已限购; 3 未开始; 4 已结束; 5 活动未预热; 6 活动已关闭
local start = redis.call('HGET', KEYS[3], 'start')
if not start then
    return 5
end
local st = redis.call('HGET', KEYS[3], 'status')
if st and st ~= '1' then
    return 6
end
local now = tonumber(ARGV[2])
if now < tonumber(start) then
    return 3
end
local finish = redis.call('HGET', KEYS[3], 'end')
if not finish or now > tonumber(finish) then
    return 4
end
if redis.call('SISMEMBER', KEYS[2], ARGV[1]) == 1 then
    return 2
end
local stock = tonumber(redis.call('GET', KEYS[1]) or '0')
if stock <= 0 then
    return 1
end
redis.call('DECR', KEYS[1])
redis.call('SADD', KEYS[2], ARGV[1])
return 0
