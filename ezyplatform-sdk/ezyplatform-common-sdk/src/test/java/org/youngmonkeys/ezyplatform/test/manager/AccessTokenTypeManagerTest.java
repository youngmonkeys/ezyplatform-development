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

package org.youngmonkeys.ezyplatform.test.manager;

import com.tvd12.test.assertion.Asserts;
import org.testng.annotations.Test;
import org.youngmonkeys.ezyplatform.manager.AccessTokenTypeManager;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public class AccessTokenTypeManagerTest {

    @Test
    public void defaultHashedTokenTypesTest() {
        // given
        AccessTokenTypeManager instance = new AccessTokenTypeManager();

        // when
        Set<String> actual = instance.getHashedTokenTypes();

        // then
        Asserts.assertEquals(
            actual,
            new HashSet<>(
                Arrays.asList(
                    "ACCESS_TOKEN",
                    "REFRESH_TOKEN",
                    "ID_TOKEN",
                    "JWT_TOKEN",
                    "WEB_MANAGEMENT_TOKEN"
                )
            ),
            false
        );
        assert instance.isHashedTokenType("ACCESS_TOKEN");
        assert !instance.isHashedTokenType("SOCKET_TOKEN");
        assert !instance.isHashedTokenType("API_KEY");
        assert !instance.isHashedTokenType(null);
    }

    @Test
    public void addAndRemoveHashedTokenTypesTest() {
        // given
        AccessTokenTypeManager instance = new AccessTokenTypeManager();

        // when
        instance.addHashedTokenTypes("LOGIN_CONFIRMATION_TOKEN", "", null);
        instance.addHashedTokenTypes("SOCKET_TOKEN");
        boolean loginConfirmationAdded =
            instance.isHashedTokenType("LOGIN_CONFIRMATION_TOKEN");
        boolean socketAdded = instance.isHashedTokenType("SOCKET_TOKEN");
        instance.removeHashedTokenTypes("SOCKET_TOKEN");

        // then
        assert loginConfirmationAdded;
        assert socketAdded;
        assert !instance.isHashedTokenType("SOCKET_TOKEN");
        assert !instance.isHashedTokenType("");
        Asserts.assertEquals(instance.getHashedTokenTypes().size(), 6);
    }

    @Test(expectedExceptions = UnsupportedOperationException.class)
    public void getHashedTokenTypesUnmodifiableTest() {
        // given
        AccessTokenTypeManager instance = new AccessTokenTypeManager();

        // when
        // then
        instance.getHashedTokenTypes().add("SOCKET_TOKEN");
    }

    @Test
    public void getInstanceTest() {
        // given
        // when
        // then
        assert AccessTokenTypeManager.getInstance()
            == AccessTokenTypeManager.getInstance();
        assert AccessTokenTypeManager.getInstance()
            .isHashedTokenType("ACCESS_TOKEN");
    }
}
