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

package org.youngmonkeys.ezyplatform.manager;

import org.youngmonkeys.ezyplatform.entity.AccessTokenType;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static com.tvd12.ezyfox.io.EzyStrings.isBlank;

public class AccessTokenTypeManager {

    private final Set<String> hashedTokenTypes =
        ConcurrentHashMap.newKeySet();

    private static final AccessTokenTypeManager INSTANCE =
        new AccessTokenTypeManager();

    public AccessTokenTypeManager() {
        addHashedTokenTypes(
            AccessTokenType.ACCESS_TOKEN.toString(),
            AccessTokenType.REFRESH_TOKEN.toString(),
            AccessTokenType.ID_TOKEN.toString(),
            AccessTokenType.JWT_TOKEN.toString(),
            AccessTokenType.WEB_MANAGEMENT_TOKEN.toString()
        );
    }

    public static AccessTokenTypeManager getInstance() {
        return INSTANCE;
    }

    public void addHashedTokenTypes(String... tokenTypes) {
        addHashedTokenTypes(Arrays.asList(tokenTypes));
    }

    public void addHashedTokenTypes(Collection<String> tokenTypes) {
        for (String tokenType : tokenTypes) {
            if (!isBlank(tokenType)) {
                hashedTokenTypes.add(tokenType);
            }
        }
    }

    public void removeHashedTokenTypes(String... tokenTypes) {
        removeHashedTokenTypes(Arrays.asList(tokenTypes));
    }

    public void removeHashedTokenTypes(Collection<String> tokenTypes) {
        hashedTokenTypes.removeAll(tokenTypes);
    }

    public boolean isHashedTokenType(String tokenType) {
        return tokenType != null
            && hashedTokenTypes.contains(tokenType);
    }

    public Set<String> getHashedTokenTypes() {
        return Collections.unmodifiableSet(
            new HashSet<>(hashedTokenTypes)
        );
    }
}
