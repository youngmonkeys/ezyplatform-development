/*
 * Copyright 2026 youngmonkeys.org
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
import org.mockito.ArgumentCaptor;
import org.testng.annotations.Test;
import org.youngmonkeys.ezyplatform.model.AdminAccessTokenModel;

import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletResponse;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.COOKIE_ACCESS_TOKEN_MAX_AGE_SECONDS;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.COOKIE_NAME_ADMIN_ACCESS_TOKEN;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.COOKIE_NAME_ADMIN_ACCESS_TOKEN_EXPIRED_AT;
import static org.youngmonkeys.ezyplatform.util.AdminLoginResponseDecorators.decorateToAddAdminAccessToken;

public class AdminLoginResponseDecoratorsTest {

    @Test
    public void cookiesExpireWithAccessTokenTest() {
        // given
        long expiredAt = System.currentTimeMillis() + 60 * 60 * 1000L;

        // when
        List<Cookie> cookies = decorate(expiredAt);

        // then
        assertCookie(cookies.get(0), COOKIE_NAME_ADMIN_ACCESS_TOKEN, "token");
        assertCookie(
            cookies.get(1),
            COOKIE_NAME_ADMIN_ACCESS_TOKEN_EXPIRED_AT,
            String.valueOf(expiredAt)
        );
        for (Cookie cookie : cookies) {
            Asserts.assertTrue(
                cookie.getMaxAge() > 3500 && cookie.getMaxAge() <= 3600
            );
        }
    }

    @Test
    public void cookiesOfAccessTokenWithoutExpirationTest() {
        // given
        // when
        List<Cookie> cookies = decorate(0L);

        // then
        for (Cookie cookie : cookies) {
            Asserts.assertEquals(
                cookie.getMaxAge(),
                COOKIE_ACCESS_TOKEN_MAX_AGE_SECONDS
            );
        }
    }

    private List<Cookie> decorate(long expiredAt) {
        HttpServletResponse response = mock(HttpServletResponse.class);
        decorateToAddAdminAccessToken(
            response,
            AdminAccessTokenModel.builder()
                .accessToken("token")
                .expiredAtTimestamp(expiredAt)
                .build()
        );
        ArgumentCaptor<Cookie> captor = ArgumentCaptor.forClass(Cookie.class);
        verify(response, times(2)).addCookie(captor.capture());
        return captor.getAllValues();
    }

    private void assertCookie(Cookie cookie, String name, String value) {
        Asserts.assertEquals(cookie.getName(), name);
        Asserts.assertEquals(cookie.getValue(), value);
        Asserts.assertEquals(cookie.getPath(), "/");
    }
}
