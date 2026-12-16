-- KEYS[1] = lock:voice:{userId}, ARGV[1] = sessionId, ARGV[2] = ttl (seconds)
if redis.call('GET', KEYS[1]) == ARGV[1] then
    return redis.call('EXPIRE', KEYS[1], tonumber(ARGV[2]))
end
return 0
