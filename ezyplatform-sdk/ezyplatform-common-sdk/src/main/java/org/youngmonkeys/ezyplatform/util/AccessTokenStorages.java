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

import org.youngmonkeys.ezyplatform.entity.AccessTokenStorageMode;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

import static com.tvd12.ezyfox.io.EzyStrings.isBlank;
import static org.youngmonkeys.ezyplatform.util.AccessTokens.hashAccessToken;
import static org.youngmonkeys.ezyplatform.util.AccessTokens.isHashedAccessToken;

public final class AccessTokenStorages {

    private AccessTokenStorages() {}

    public static String toStoredToken(
        String accessToken,
        boolean hashed,
        AccessTokenStorageMode storageMode
    ) {
        if (!hashed
            || isBlank(accessToken)
            || storageMode == AccessTokenStorageMode.PLAIN
        ) {
            return accessToken;
        }
        return hashAccessToken(accessToken);
    }

    public static List<String> toLookupTokens(String accessToken) {
        if (isBlank(accessToken)) {
            return Collections.emptyList();
        }
        if (isHashedAccessToken(accessToken)) {
            return Collections.singletonList(hashAccessToken(accessToken));
        }
        return Arrays.asList(
            hashAccessToken(accessToken),
            accessToken
        );
    }

    public static <T> T pickHashedFirst(
        Collection<T> entities,
        Function<T, String> storedTokenGetter
    ) {
        if (entities == null || entities.isEmpty()) {
            return null;
        }
        T answer = null;
        for (T entity : entities) {
            if (isHashedAccessToken(storedTokenGetter.apply(entity))) {
                return entity;
            }
            if (answer == null) {
                answer = entity;
            }
        }
        return answer;
    }

    public static boolean isReusableStoredToken(String storedToken) {
        return !isBlank(storedToken)
            && !isHashedAccessToken(storedToken);
    }
}
