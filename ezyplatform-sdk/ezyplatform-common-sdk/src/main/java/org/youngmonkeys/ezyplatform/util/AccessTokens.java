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

package org.youngmonkeys.ezyplatform.util;

import com.tvd12.ezyfox.io.EzyBytes;
import com.tvd12.ezyfox.io.EzyLongs;
import com.tvd12.ezyfox.security.EzyAesCrypt;
import com.tvd12.ezyfox.security.EzySHA256;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import static com.tvd12.ezyfox.io.EzyStrings.isBlank;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.*;
import static org.youngmonkeys.ezyplatform.util.Hexes.decodeLowercaseHex;
import static org.youngmonkeys.ezyplatform.util.Hexes.toLowercaseHex;

public final class AccessTokens {

    public static final int HEADER_LENGTH = 64;
    public static final String HASHED_ACCESS_TOKEN_PREFIX = "sha256_";
    public static final int LOG_VISIBLE_LENGTH = 8;

    private AccessTokens() {}

    public static String generateAccessToken(
        String source,
        long sourceId,
        byte[] encryptionKey
    ) {
        if (encryptionKey == null) {
            throw new IllegalStateException("server's not ready yet");
        }
        byte[] encryptedSourceIdBytes;
        try {
            byte[] sourceIdBytes = EzyBytes.getBytes(sourceId);
            encryptedSourceIdBytes = EzyAesCrypt
                .getDefault()
                .encrypt(sourceIdBytes, encryptionKey);
        } catch (Exception e) {
            throw new IllegalStateException(
                "can not generate access token for " + source +
                    " id: " + sourceId,
                e
            );
        }
        String header = toLowercaseHex(encryptedSourceIdBytes);
        String body = SecureRandomHashGenerators.generate(
            "accessToken",
            source,
            String.valueOf(sourceId)
        );
        return header + body;
    }

    public static long extractSourceId(
        String accessToken,
        byte[] encryptionKey
    ) {
        if (encryptionKey == null) {
            throw new IllegalStateException(
                "server's not ready yet"
            );
        }
        if (accessToken == null
            || accessToken.length() < HEADER_LENGTH
        ) {
            return ZERO_LONG;
        }
        try {
            String hexHeader = accessToken
                .substring(ZERO, HEADER_LENGTH);
            byte[] encryptedSourceIdBytes = decodeLowercaseHex(
                hexHeader
            );
            byte[] sourceIdBytes = EzyAesCrypt.getDefault()
                .decrypt(
                    encryptedSourceIdBytes,
                    encryptionKey
                );
            return EzyLongs.bin2long(sourceIdBytes);
        } catch (Exception e) {
            return ZERO_LONG;
        }
    }

    public static String hashAccessToken(String accessToken) {
        if (isBlank(accessToken)) {
            return NULL_STRING;
        }
        return HASHED_ACCESS_TOKEN_PREFIX
            + EzySHA256.cryptUtfToLowercase(accessToken);
    }

    public static boolean isHashedAccessToken(String storedToken) {
        return storedToken != null
            && storedToken.startsWith(HASHED_ACCESS_TOKEN_PREFIX);
    }

    public static boolean matchesAccessToken(
        String accessToken,
        String storedToken
    ) {
        if (isBlank(accessToken) || isBlank(storedToken)) {
            return false;
        }
        String expectedToken = isHashedAccessToken(storedToken)
            ? hashAccessToken(accessToken)
            : accessToken;
        return MessageDigest.isEqual(
            expectedToken.getBytes(StandardCharsets.UTF_8),
            storedToken.getBytes(StandardCharsets.UTF_8)
        );
    }

    public static String toLogAccessToken(String accessToken) {
        if (isBlank(accessToken)) {
            return accessToken;
        }
        if (accessToken.length() <= LOG_VISIBLE_LENGTH) {
            return "***";
        }
        return accessToken.substring(ZERO, LOG_VISIBLE_LENGTH) + "***";
    }

    public static String toResponseAccessToken(String storedToken) {
        return isHashedAccessToken(storedToken) ? NULL_STRING : storedToken;
    }

    public static String extractBearerToken(
        String text
    ) {
        if (isBlank(text)) {
            return NULL_STRING;
        }
        String accessToken = text;
        if (text.startsWith(PREFIX_BEARER_TOKEN)) {
            accessToken = text
                .substring(PREFIX_BEARER_TOKEN.length());
        }
        return accessToken;
    }
}
