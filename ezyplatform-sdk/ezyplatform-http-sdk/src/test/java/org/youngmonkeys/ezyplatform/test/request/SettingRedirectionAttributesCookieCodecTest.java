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

package org.youngmonkeys.ezyplatform.test.request;

import com.tvd12.ezyfox.function.EzyExceptionFunction;
import com.tvd12.ezyhttp.server.core.request.RedirectionAttributesCookieCodec;
import com.tvd12.test.assertion.Asserts;
import org.mockito.ArgumentCaptor;
import org.testng.annotations.Test;
import org.youngmonkeys.ezyplatform.request.SettingRedirectionAttributesCookieCodec;
import org.youngmonkeys.ezyplatform.service.SettingService;

import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class SettingRedirectionAttributesCookieCodecTest {

    private static final String SETTING_NAME = "redirect_attributes_secret";
    private static final String SECRET = "shared-secret";
    private static final String ENCRYPTED_SECRET = "encrypted-secret";
    private static final String VALUE = "{}";

    @SuppressWarnings("unchecked")
    @Test
    public void useSettingSecretWhenItIsAvailableTest() throws Exception {
        // given
        SettingService settingService = mock(SettingService.class);
        SettingRedirectionAttributesCookieCodec sut =
            new SettingRedirectionAttributesCookieCodec(
                settingService,
                SETTING_NAME
            );
        RedirectionAttributesCookieCodec otherNodeCodec =
            new RedirectionAttributesCookieCodec(SECRET);
        ArgumentCaptor<EzyExceptionFunction<String, Object>> converter =
            ArgumentCaptor.forClass(EzyExceptionFunction.class);
        verify(settingService).addValueConverter(
            eq(SETTING_NAME),
            converter.capture()
        );
        verify(settingService).scheduleCacheValue(SETTING_NAME);

        // when
        String encodedBefore = sut.encode(VALUE);
        String decodedBefore = sut.decode(encodedBefore);
        when(settingService.decryptValue(ENCRYPTED_SECRET))
            .thenReturn(SECRET);
        Object secretKey = converter.getValue().apply(ENCRYPTED_SECRET);
        when(settingService.getCachedValue(SETTING_NAME))
            .thenReturn(secretKey);
        String encodedAfter = sut.encode(VALUE);

        // then
        Asserts.assertEquals(decodedBefore, VALUE);
        Asserts.assertNull(otherNodeCodec.decode(encodedBefore));
        Asserts.assertEquals(otherNodeCodec.decode(encodedAfter), VALUE);
        Asserts.assertEquals(sut.decode(encodedAfter), VALUE);
    }

    @SuppressWarnings("unchecked")
    @Test
    public void useRandomSecretWhenSettingIsBlankTest() throws Exception {
        // given
        SettingService settingService = mock(SettingService.class);
        SettingRedirectionAttributesCookieCodec sut =
            new SettingRedirectionAttributesCookieCodec(
                settingService,
                SETTING_NAME
            );
        ArgumentCaptor<EzyExceptionFunction<String, Object>> converter =
            ArgumentCaptor.forClass(EzyExceptionFunction.class);
        verify(settingService).addValueConverter(
            eq(SETTING_NAME),
            converter.capture()
        );
        verify(settingService).scheduleCacheValue(SETTING_NAME);

        // when
        when(settingService.decryptValue("")).thenReturn("");
        Object secretKey = converter.getValue().apply("");

        // then
        Asserts.assertNull(secretKey);
        Asserts.assertEquals(sut.decode(sut.encode(VALUE)), VALUE);
    }
}
