package com.example.backend.security;

import org.apache.commons.codec.digest.DigestUtils;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TokenBlacklistServiceTest {

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ValueOperations<String, Object> valueOperations;

    @InjectMocks
    private TokenBlacklistService tokenBlacklistService;

    private static final String BLACKLIST_PREFIX = "token:blacklist:";
    private static final String TEST_TOKEN = "eyJhbGciOiJIUzI1NiJ9.test.payload";

    // ════════════════════════════════════════════════════════════════════
    //  blacklistToken() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("blacklistToken()")
    class BlacklistTokenTests {

        @Test
        @DisplayName("应正确调用Redis存储黑名单令牌")
        void blacklistToken_shouldCallRedisSet() {
            // Arrange
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);

            // Act
            tokenBlacklistService.blacklistToken(TEST_TOKEN, 3600L);

            // Assert
            verify(valueOperations).set(anyString(), eq("1"), any(Duration.class));
        }

        @Test
        @DisplayName("应使用正确的key前缀和SHA256哈希")
        void blacklistToken_shouldUseCorrectKeyPrefixAndSha256Hash() {
            // Arrange
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            String expectedKey = BLACKLIST_PREFIX + DigestUtils.sha256Hex(TEST_TOKEN);

            // Act
            tokenBlacklistService.blacklistToken(TEST_TOKEN, 3600L);

            // Assert
            verify(valueOperations).set(eq(expectedKey), eq("1"), any(Duration.class));
        }

        @Test
        @DisplayName("应使用正确的过期时间")
        void blacklistToken_shouldUseCorrectDuration() {
            // Arrange
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            ArgumentCaptor<Duration> durationCaptor = ArgumentCaptor.forClass(Duration.class);

            // Act
            tokenBlacklistService.blacklistToken(TEST_TOKEN, 1800L);

            // Assert
            verify(valueOperations).set(anyString(), eq("1"), durationCaptor.capture());
            assertEquals(Duration.ofSeconds(1800L), durationCaptor.getValue());
        }

        @Test
        @DisplayName("应对不同token生成不同的key")
        void blacklistToken_differentTokens_shouldGenerateDifferentKeys() {
            // Arrange
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            String otherToken = "eyJhbGciOiJIUzI1NiJ9.other.payload";
            String key1 = BLACKLIST_PREFIX + DigestUtils.sha256Hex(TEST_TOKEN);
            String key2 = BLACKLIST_PREFIX + DigestUtils.sha256Hex(otherToken);

            // Act
            tokenBlacklistService.blacklistToken(TEST_TOKEN, 3600L);
            tokenBlacklistService.blacklistToken(otherToken, 7200L);

            // Assert
            assertNotEquals(key1, key2);
            verify(valueOperations, times(2)).set(anyString(), eq("1"), any(Duration.class));
        }

        @Test
        @DisplayName("应存储值为字符串1")
        void blacklistToken_shouldStoreValueOne() {
            // Arrange
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);

            // Act
            tokenBlacklistService.blacklistToken(TEST_TOKEN, 3600L);

            // Assert
            verify(valueOperations).set(anyString(), eq("1"), any(Duration.class));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  isBlacklisted() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("isBlacklisted()")
    class IsBlacklistedTests {

        @Test
        @DisplayName("令牌在黑名单中时应返回true")
        void isBlacklisted_tokenInBlacklist_shouldReturnTrue() {
            // Arrange
            String expectedKey = BLACKLIST_PREFIX + DigestUtils.sha256Hex(TEST_TOKEN);
            when(redisTemplate.hasKey(expectedKey)).thenReturn(true);

            // Act
            boolean result = tokenBlacklistService.isBlacklisted(TEST_TOKEN);

            // Assert
            assertTrue(result);
        }

        @Test
        @DisplayName("令牌不在黑名单中时应返回false")
        void isBlacklisted_tokenNotInBlacklist_shouldReturnFalse() {
            // Arrange
            String expectedKey = BLACKLIST_PREFIX + DigestUtils.sha256Hex(TEST_TOKEN);
            when(redisTemplate.hasKey(expectedKey)).thenReturn(false);

            // Act
            boolean result = tokenBlacklistService.isBlacklisted(TEST_TOKEN);

            // Assert
            assertFalse(result);
        }

        @Test
        @DisplayName("Redis返回null时应返回false")
        void isBlacklisted_redisReturnsNull_shouldReturnFalse() {
            // Arrange
            String expectedKey = BLACKLIST_PREFIX + DigestUtils.sha256Hex(TEST_TOKEN);
            when(redisTemplate.hasKey(expectedKey)).thenReturn(null);

            // Act
            boolean result = tokenBlacklistService.isBlacklisted(TEST_TOKEN);

            // Assert
            assertFalse(result);
        }

        @Test
        @DisplayName("应使用SHA256哈希后的key查询Redis")
        void isBlacklisted_shouldUseSha256HashedKey() {
            // Arrange
            String expectedKey = BLACKLIST_PREFIX + DigestUtils.sha256Hex(TEST_TOKEN);
            when(redisTemplate.hasKey(expectedKey)).thenReturn(true);

            // Act
            tokenBlacklistService.isBlacklisted(TEST_TOKEN);

            // Assert
            verify(redisTemplate).hasKey(expectedKey);
        }

        @Test
        @DisplayName("不同token应查询不同的key")
        void isBlacklisted_differentTokens_shouldQueryDifferentKeys() {
            // Arrange
            String otherToken = "eyJhbGciOiJIUzI1NiJ9.other.payload";
            String key1 = BLACKLIST_PREFIX + DigestUtils.sha256Hex(TEST_TOKEN);
            String key2 = BLACKLIST_PREFIX + DigestUtils.sha256Hex(otherToken);
            when(redisTemplate.hasKey(key1)).thenReturn(true);
            when(redisTemplate.hasKey(key2)).thenReturn(false);

            // Act
            boolean result1 = tokenBlacklistService.isBlacklisted(TEST_TOKEN);
            boolean result2 = tokenBlacklistService.isBlacklisted(otherToken);

            // Assert
            assertTrue(result1);
            assertFalse(result2);
            verify(redisTemplate).hasKey(key1);
            verify(redisTemplate).hasKey(key2);
        }
    }
}
