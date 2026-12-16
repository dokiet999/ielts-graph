-- KEYS[1] = lock:voice:{userId}, ARGV[1] = sessionId
if redis.call('GET', KEYS[1]) == ARGV[1] then
    return redis.call('DEL', KEYS[1])
end
return 0
