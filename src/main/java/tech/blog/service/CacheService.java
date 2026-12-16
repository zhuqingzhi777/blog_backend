package tech.blog.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Set;
import java.util.function.Supplier;

/** Redis 只作加速，不作为数据源；全部可重建（NFR-05） */
@Service
@RequiredArgsConstructor
public class CacheService {
  private final StringRedisTemplate redis;
  private final ObjectMapper mapper;

  public <T> T getOrLoad(String key, TypeReference<T> type, Duration ttl, Supplier<T> loader) {
    String raw = redis.opsForValue().get(key);
    if (raw != null) {
      try { return mapper.readValue(raw, type); } catch (JsonProcessingException ignored) { /* 脏数据回源 */ }
    }
    T value = loader.get();
    try { redis.opsForValue().set(key, mapper.writeValueAsString(value), ttl); }
    catch (JsonProcessingException ignored) { /* 序列化失败不影响正确性 */ }
    return value;
  }

  public void evict(String... keys) {
    for (String k : keys) redis.delete(k);
  }

  /** 按前缀批量清列表缓存；单人博客量小，SCAN 足够 */
  public void evictByPrefix(String prefix) {
    Set<String> keys = redis.keys(prefix + "*");
    if (keys != null && !keys.isEmpty()) redis.delete(keys);
  }
}
