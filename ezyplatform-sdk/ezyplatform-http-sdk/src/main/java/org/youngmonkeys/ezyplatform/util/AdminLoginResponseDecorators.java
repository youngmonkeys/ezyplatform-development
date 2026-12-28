/*
 * Copyright 2024 youngmonkeys.org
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

import org.youngmonkeys.ezyplatform.model.AdminAccessTokenModel;

import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletResponse;

import static org.youngmonkeys.ezyplatform.constant.CommonConstants.COOKIE_NAME_ADMIN_ACCESS_TOKEN;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.COOKIE_NAME_ADMIN_ACCESS_TOKEN_EXPIRED_AT;
import static org.youngmonkeys.ezyplatform.util.AccessTokens.getAccessTokenMaxAge;

public final class AdminLoginResponseDecorators {

    private AdminLoginResponseDecorators() {}

    public static void decorateToAddAdminAccessToken(
        HttpServletResponse response,
        AdminAccessTokenModel accessToken
    ) {
        response.addCookie(
            newAccessTokenCookie(
                COOKIE_NAME_ADMIN_ACCESS_TOKEN,
                accessToken
            )
        );
        response.addCookie(
            newAccessTokenExpiredAtCookie(
                COOKIE_NAME_ADMIN_ACCESS_TOKEN_EXPIRED_AT,
                accessToken
            )
        );
    }

    public static Cookie newAccessTokenCookie(
        String cookieName,
        AdminAccessTokenModel accessToken
    ) {
        Cookie accessTokenCookie = new Cookie(
            cookieName,
            accessToken.getAccessToken()
        );
        accessTokenCookie.setPath("/");
        accessTokenCookie.setMaxAge(
            getAccessTokenMaxAge(
                accessToken.getAccessToken(),
                accessToken.getExpiredAtTimestamp()
            )
        );
        return accessTokenCookie;
    }

    public static Cookie newAccessTokenExpiredAtCookie(
        String cookieName,
        AdminAccessTokenModel accessToken
    ) {
        Cookie accessTokenExpiredAtCookie = new Cookie(
            cookieName,
            String.valueOf(accessToken.getExpiredAtTimestamp())
        );
        accessTokenExpiredAtCookie.setPath("/");
        accessTokenExpiredAtCookie.setMaxAge(
            getAccessTokenMaxAge(
                accessToken.getAccessToken(),
                accessToken.getExpiredAtTimestamp()
            )
        );
        return accessTokenExpiredAtCookie;
    }
}
