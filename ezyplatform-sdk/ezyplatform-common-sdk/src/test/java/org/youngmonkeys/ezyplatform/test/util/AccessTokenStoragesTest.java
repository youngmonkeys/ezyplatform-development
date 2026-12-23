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
import org.testng.annotations.Test;
import org.youngmonkeys.ezyplatform.entity.AccessTokenStorageMode;
import org.youngmonkeys.ezyplatform.entity.AdminAccessToken;
import org.youngmonkeys.ezyplatform.util.AccessTokenStorages;
import org.youngmonkeys.ezyplatform.util.AccessTokens;

import java.util.Arrays;
import java.util.Collections;

public class AccessTokenStoragesTest {

    private static final String RAW_TOKEN = "0123456789abcdef";

    @Test
    public void toStoredTokenTest() {
        // given
        String hashedToken = AccessTokens.hashAccessToken(RAW_TOKEN);

        // when
        // then
        Asserts.assertEquals(
            AccessTokenStorages.toStoredToken(
                RAW_TOKEN,
                true,
                AccessTokenStorageMode.HASH
            ),
            hashedToken
        );
        Asserts.assertEquals(
            AccessTokenStorages.toStoredToken(
                RAW_TOKEN,
                false,
                AccessTokenStorageMode.HASH
            ),
            RAW_TOKEN
        );
        Asserts.assertEquals(
            AccessTokenStorages.toStoredToken(
                RAW_TOKEN,
                true,
                AccessTokenStorageMode.PLAIN
            ),
            RAW_TOKEN
        );
        Asserts.assertEquals(
            AccessTokenStorages.toStoredToken(
                RAW_TOKEN,
                true,
                null
            ),
            hashedToken
        );
        Asserts.assertNull(
            AccessTokenStorages.toStoredToken(
                null,
                true,
                AccessTokenStorageMode.HASH
            )
        );
    }

    @Test
    public void toLookupTokensTest() {
        // given
        // when
        // then
        Asserts.assertEquals(
            AccessTokenStorages.toLookupTokens(RAW_TOKEN),
            Arrays.asList(
                AccessTokens.hashAccessToken(RAW_TOKEN),
                RAW_TOKEN
            )
        );
        assert AccessTokenStorages.toLookupTokens(null).isEmpty();
        assert AccessTokenStorages.toLookupTokens(" ").isEmpty();
    }

    @Test
    public void toLookupTokensOfStoredHashTest() {
        // given
        String storedHash = AccessTokens.hashAccessToken(RAW_TOKEN);

        // when
        // then
        Asserts.assertEquals(
            AccessTokenStorages.toLookupTokens(storedHash),
            Collections.singletonList(AccessTokens.hashAccessToken(storedHash))
        );
    }

    @Test
    public void pickHashedFirstTest() {
        // given
        AdminAccessToken rawEntity = newAdminAccessToken(RAW_TOKEN);
        AdminAccessToken hashedEntity = newAdminAccessToken(
            AccessTokens.hashAccessToken(RAW_TOKEN)
        );

        // when
        AdminAccessToken pickedFromBoth = AccessTokenStorages.pickHashedFirst(
            Arrays.asList(rawEntity, hashedEntity),
            AdminAccessToken::getToken
        );
        AdminAccessToken pickedFromRaw = AccessTokenStorages.pickHashedFirst(
            Collections.singletonList(rawEntity),
            AdminAccessToken::getToken
        );
        AdminAccessToken pickedFromEmpty = AccessTokenStorages.pickHashedFirst(
            Collections.emptyList(),
            AdminAccessToken::getToken
        );
        AdminAccessToken pickedFromNull = AccessTokenStorages.pickHashedFirst(
            null,
            AdminAccessToken::getToken
        );

        // then
        assert pickedFromBoth == hashedEntity;
        assert pickedFromRaw == rawEntity;
        Asserts.assertNull(pickedFromEmpty);
        Asserts.assertNull(pickedFromNull);
    }

    @Test
    public void isReusableStoredTokenTest() {
        // given
        // when
        // then
        assert AccessTokenStorages.isReusableStoredToken(RAW_TOKEN);
        assert !AccessTokenStorages.isReusableStoredToken(
            AccessTokens.hashAccessToken(RAW_TOKEN)
        );
        assert !AccessTokenStorages.isReusableStoredToken(null);
        assert !AccessTokenStorages.isReusableStoredToken("");
    }

    private static AdminAccessToken newAdminAccessToken(String token) {
        AdminAccessToken entity = new AdminAccessToken();
        entity.setToken(token);
        return entity;
    }
}
