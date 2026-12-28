/*
 * Copyright 2022 youngmonkeys.org
 * 
 * Licensed under the ezyplatform, Version 1.0.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * 
 *     https://youngmonkeys.org/licenses/ezyplatform-1.0.0.txt
 * 
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
*/

package org.youngmonkeys.ezyplatform.test.util;

import com.tvd12.test.assertion.Asserts;
import com.tvd12.test.performance.Performance;
import org.testng.annotations.Test;
import org.youngmonkeys.ezyplatform.exception.AdminAccessTokenExpiredException;
import org.youngmonkeys.ezyplatform.exception.AdminInvalidAccessTokenException;
import org.youngmonkeys.ezyplatform.exception.UserAccessTokenExpiredException;
import org.youngmonkeys.ezyplatform.exception.UserInvalidAccessTokenException;
import org.youngmonkeys.ezyplatform.util.AccessTokens;

import java.util.concurrent.ThreadLocalRandom;

import static org.youngmonkeys.ezyplatform.constant.CommonConstants.COOKIE_ACCESS_TOKEN_MAX_AGE_SECONDS;

public class AccessTokensTest {

    private static final int HASHED_ACCESS_TOKEN_LENGTH = 71;

    public static void main(String[] args) {
        long time = Performance.create()
            .test(() -> {
                long sourceId = ThreadLocalRandom
                    .current()
                    .nextLong(0, Long.MAX_VALUE);
                String token = AccessTokens.generateAccessToken(
                    "admin",
                    sourceId
                );
                long extractedSourceId = AccessTokens.extractSourceId(
                    token
                );
                assert sourceId == extractedSourceId;
            })
            .getTime();
        System.out.println(time);
    }

    @Test
    public void test() {
        // given
        long sourceId = ThreadLocalRandom
            .current()
            .nextLong(0, Long.MAX_VALUE);

        // when
        String token = AccessTokens.generateAccessToken(
            "admin",
            sourceId
        );
        String secondToken = AccessTokens.generateAccessToken(
            "admin",
            sourceId
        );
        long extractedSourceId = AccessTokens.extractSourceId(
            token
        );

        // then
        assert token.matches(sourceId + "_[0-9a-f]{64}");
        assert !token.equals(secondToken);
        assert sourceId == extractedSourceId;
    }

    @Test
    public void hashAccessTokenTest() {
        // given
        String token = AccessTokens.generateAccessToken(
            "admin",
            1L
        );
        String secondToken = AccessTokens.generateAccessToken(
            "admin",
            1L
        );

        // when
        String hashedToken = AccessTokens.hashAccessToken(token);
        String hashedTokenAgain = AccessTokens.hashAccessToken(token);
        String hashedSecondToken = AccessTokens.hashAccessToken(secondToken);
        String hashedAbc = AccessTokens.hashAccessToken("abc");

        // then
        Asserts.assertEquals(hashedToken.length(), HASHED_ACCESS_TOKEN_LENGTH);
        assert hashedToken.matches("sha256_[0-9a-f]{64}");
        Asserts.assertEquals(hashedTokenAgain, hashedToken);
        assert !hashedSecondToken.equals(hashedToken);
        assert !hashedToken.equals(token);
        Asserts.assertEquals(
            hashedAbc,
            "sha256_ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        );
    }

    @Test
    public void hashBlankAccessTokenTest() {
        // given
        // when
        // then
        Asserts.assertNull(AccessTokens.hashAccessToken(null));
        Asserts.assertNull(AccessTokens.hashAccessToken(""));
        Asserts.assertNull(AccessTokens.hashAccessToken("   "));
    }

    @Test
    public void isHashedAccessTokenTest() {
        // given
        String token = AccessTokens.generateAccessToken(
            "user",
            ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE)
        );

        // when
        String hashedToken = AccessTokens.hashAccessToken(token);

        // then
        assert AccessTokens.isHashedAccessToken(hashedToken);
        assert !AccessTokens.isHashedAccessToken(token);
        assert !AccessTokens.isHashedAccessToken(null);
        assert !AccessTokens.isHashedAccessToken("");
        assert !AccessTokens.isHashedAccessToken("SHA256_" + token);
        assert !AccessTokens.isHashedAccessToken("sha256:" + token);
    }

    @Test
    public void matchesAccessTokenTest() {
        // given
        String token = AccessTokens.generateAccessToken(
            "user",
            ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE)
        );
        String otherToken = AccessTokens.generateAccessToken(
            "user",
            ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE)
        );
        String hashedToken = AccessTokens.hashAccessToken(token);

        // when
        // then
        assert AccessTokens.matchesAccessToken(token, hashedToken);
        assert AccessTokens.matchesAccessToken(token, token);
        assert !AccessTokens.matchesAccessToken(otherToken, hashedToken);
        assert !AccessTokens.matchesAccessToken(otherToken, token);
        assert !AccessTokens.matchesAccessToken(hashedToken, hashedToken);
        assert !AccessTokens.matchesAccessToken(token.toUpperCase(), token);
    }

    @Test
    public void matchesBlankAccessTokenTest() {
        // given
        String token = "abc";
        String hashedToken = AccessTokens.hashAccessToken(token);

        // when
        // then
        assert !AccessTokens.matchesAccessToken(null, hashedToken);
        assert !AccessTokens.matchesAccessToken("", token);
        assert !AccessTokens.matchesAccessToken(" ", token);
        assert !AccessTokens.matchesAccessToken(token, null);
        assert !AccessTokens.matchesAccessToken(token, "");
        assert !AccessTokens.matchesAccessToken(null, null);
    }

    @Test
    public void toResponseAccessTokenTest() {
        // given
        String token = "abc";

        // when
        // then
        Asserts.assertEquals(AccessTokens.toResponseAccessToken(token), token);
        Asserts.assertNull(
            AccessTokens.toResponseAccessToken(AccessTokens.hashAccessToken(token))
        );
        Asserts.assertNull(AccessTokens.toResponseAccessToken(null));
    }

    @Test
    public void extractSourceIdOfInvalidTokenTest() {
        // given
        String oldFormatToken =
            AccessTokens.hashAccessToken("a").substring(7)
                + AccessTokens.hashAccessToken("b").substring(7);

        // when
        // then
        Asserts.assertEquals(oldFormatToken.length(), 128);
        for (String token : new String[] {
            null,
            "",
            "257",
            "_abc",
            "-1_abc",
            "abc_def",
            "99999999999999999999_abc",
            oldFormatToken,
            AccessTokens.hashAccessToken("abc")
        }) {
            Asserts.assertZero(AccessTokens.extractSourceId(token));
        }
    }

    @Test
    public void changedSourceIdDoesNotMatchStoredTokenTest() {
        // given
        String token = AccessTokens.generateAccessToken("admin", 257L);
        String storedToken = AccessTokens.hashAccessToken(token);

        // when
        String changedToken = "1" + token.substring(token.indexOf('_'));

        // then
        assert AccessTokens.matchesAccessToken(token, storedToken);
        assert !AccessTokens.matchesAccessToken(changedToken, storedToken);
    }

    @Test
    public void extractBearerTokenTest() {
        // given
        String accessToken = "123456";

        // when
        String tokenFromNull = AccessTokens.extractBearerToken(null);
        String tokenFromBlank = AccessTokens.extractBearerToken("");
        String tokenFromRawToken = AccessTokens.extractBearerToken(
            accessToken
        );
        String tokenFromBearerToken = AccessTokens.extractBearerToken(
            "Bearer " + accessToken
        );
        String tokenFromInvalidBearerValue =
            AccessTokens.extractBearerToken(
                "Authorization: Bearer " + accessToken
            );

        // then
        Asserts.assertNull(tokenFromNull);
        Asserts.assertNull(tokenFromBlank);
        Asserts.assertEquals(tokenFromRawToken, accessToken);
        Asserts.assertEquals(tokenFromBearerToken, accessToken);
        Asserts.assertEquals(
            tokenFromInvalidBearerValue,
            "Authorization: Bearer " + accessToken
        );
    }

    @Test
    public void toLogAccessTokenTest() {
        // given
        String accessToken = "0123456789abcdef0123456789abcdef";

        // when
        String logToken = AccessTokens.toLogAccessToken(accessToken);
        String shortLogToken = AccessTokens.toLogAccessToken("0123");

        // then
        Asserts.assertEquals(logToken, "01234567***");
        Asserts.assertEquals(shortLogToken, "***");
        Asserts.assertNull(AccessTokens.toLogAccessToken(null));
        Asserts.assertEquals(AccessTokens.toLogAccessToken(""), "");
    }

    @Test
    public void accessTokenExceptionMessagesDoNotContainTokenTest() {
        // given
        String accessToken = "0123456789abcdef0123456789abcdef";

        // when
        String[] messages = {
            new AdminAccessTokenExpiredException(accessToken).getMessage(),
            new UserAccessTokenExpiredException(accessToken).getMessage(),
            new AdminInvalidAccessTokenException(accessToken).getMessage(),
            new UserInvalidAccessTokenException(accessToken).getMessage()
        };

        // then
        for (String message : messages) {
            Asserts.assertFalse(message.contains(accessToken));
            Asserts.assertTrue(message.endsWith(": 01234567***"));
        }
    }

    @Test
    public void getAccessTokenMaxAgeOfBlankTokenTest() {
        long expiredAt = System.currentTimeMillis() + 60 * 60 * 1000L;
        for (String accessToken : new String[] {null, "", " "}) {
            Asserts.assertEquals(
                AccessTokens.getAccessTokenMaxAge(accessToken, expiredAt),
                0
            );
        }
    }

    @Test
    public void getAccessTokenMaxAgeWithoutExpirationTest() {
        for (long expiredAt : new long[] {0L, -1L}) {
            Asserts.assertEquals(
                AccessTokens.getAccessTokenMaxAge("token", expiredAt),
                COOKIE_ACCESS_TOKEN_MAX_AGE_SECONDS
            );
        }
    }

    @Test
    public void getAccessTokenMaxAgeFollowsExpirationTest() {
        long now = System.currentTimeMillis();

        int maxAge = AccessTokens.getAccessTokenMaxAge(
            "token",
            now + 60 * 60 * 1000L
        );

        Asserts.assertTrue(maxAge > 3500 && maxAge <= 3600);
        Asserts.assertEquals(
            AccessTokens.getAccessTokenMaxAge("token", now - 10_000L),
            0
        );
        Asserts.assertEquals(
            AccessTokens.getAccessTokenMaxAge(
                "token",
                now + 2000L * COOKIE_ACCESS_TOKEN_MAX_AGE_SECONDS
            ),
            COOKIE_ACCESS_TOKEN_MAX_AGE_SECONDS
        );
    }
}
