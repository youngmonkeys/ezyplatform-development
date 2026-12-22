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

package org.youngmonkeys.ezyplatform.test.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tvd12.test.assertion.Asserts;
import org.mockito.ArgumentCaptor;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import org.youngmonkeys.ezyplatform.converter.DefaultEntityToModelConverter;
import org.youngmonkeys.ezyplatform.converter.DefaultModelToEntityConverter;
import org.youngmonkeys.ezyplatform.converter.DefaultResultToModelConverter;
import org.youngmonkeys.ezyplatform.entity.AccessTokenStatus;
import org.youngmonkeys.ezyplatform.entity.AccessTokenStorageMode;
import org.youngmonkeys.ezyplatform.entity.AccessTokenType;
import org.youngmonkeys.ezyplatform.entity.AdminAccessToken;
import org.youngmonkeys.ezyplatform.model.AdminAccessTokenModel;
import org.youngmonkeys.ezyplatform.repo.AdminAccessTokenRepository;
import org.youngmonkeys.ezyplatform.repo.AdminRepository;
import org.youngmonkeys.ezyplatform.service.AdminAccessTokenService;
import org.youngmonkeys.ezyplatform.service.DefaultAdminService;
import org.youngmonkeys.ezyplatform.time.ClockProxy;
import org.youngmonkeys.ezyplatform.util.AccessTokens;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.TimeUnit;

import static org.mockito.Mockito.*;

public class DefaultAdminServiceAccessTokenTest {

    private ClockProxy clock;
    private AdminAccessTokenService accessTokenService;
    private AdminAccessTokenRepository accessTokenRepository;
    private DefaultAdminService instance;

    private static final long OWNER_ID = 100L;
    private static final String RAW_TOKEN = "0123456789abcdef0123456789abcdef";
    private static final String HASHED_TOKEN =
        AccessTokens.hashAccessToken(RAW_TOKEN);

    @BeforeMethod
    public void setup() {
        clock = mock(ClockProxy.class);
        when(clock.nowDateTime()).thenReturn(LocalDateTime.now());
        accessTokenService = mock(AdminAccessTokenService.class);
        accessTokenRepository = mock(AdminAccessTokenRepository.class);
        instance = new DefaultAdminService(
            clock,
            accessTokenService,
            mock(AdminRepository.class),
            accessTokenRepository,
            new DefaultEntityToModelConverter(ZoneId.systemDefault()),
            new DefaultModelToEntityConverter(clock, new ObjectMapper()),
            mock(DefaultResultToModelConverter.class)
        );
    }

    @Test
    public void issueHashedAccessTokenTest() {
        // given
        when(accessTokenService.generateAccessToken(OWNER_ID))
            .thenReturn(RAW_TOKEN);
        when(accessTokenService.getAccessTokenStorageMode())
            .thenReturn(AccessTokenStorageMode.HASH);

        // when
        AdminAccessTokenModel actual = instance.issueAdminAccessToken(
            OWNER_ID,
            AccessTokenType.SOCKET_TOKEN.toString(),
            AccessTokenStatus.ACTIVATED.toString(),
            1,
            TimeUnit.DAYS,
            true
        );

        // then
        Asserts.assertEquals(actual.getAccessToken(), RAW_TOKEN);
        ArgumentCaptor<AdminAccessToken> captor =
            ArgumentCaptor.forClass(AdminAccessToken.class);
        verify(accessTokenRepository, times(1)).save(captor.capture());
        Asserts.assertEquals(captor.getValue().getToken(), HASHED_TOKEN);
        Asserts.assertEquals(captor.getValue().getAdminId(), OWNER_ID);
        Asserts.assertEquals(
            captor.getValue().getTokenType(),
            AccessTokenType.SOCKET_TOKEN.toString()
        );
    }

    @Test
    public void issueRawAccessTokenTest() {
        // given
        when(accessTokenService.generateAccessToken(OWNER_ID))
            .thenReturn(RAW_TOKEN);
        when(accessTokenService.getAccessTokenStorageMode())
            .thenReturn(AccessTokenStorageMode.HASH);

        // when
        AdminAccessTokenModel actual = instance.issueAdminAccessToken(
            OWNER_ID,
            AccessTokenType.SOCKET_TOKEN.toString(),
            AccessTokenStatus.ACTIVATED.toString(),
            1,
            TimeUnit.DAYS,
            false
        );

        // then
        Asserts.assertEquals(actual.getAccessToken(), RAW_TOKEN);
        ArgumentCaptor<AdminAccessToken> captor =
            ArgumentCaptor.forClass(AdminAccessToken.class);
        verify(accessTokenRepository, times(1)).save(captor.capture());
        Asserts.assertEquals(captor.getValue().getToken(), RAW_TOKEN);
    }

    @Test
    public void issueAccessTokenPlainModeTest() {
        // given
        when(accessTokenService.generateAccessToken(OWNER_ID))
            .thenReturn(RAW_TOKEN);
        when(accessTokenService.getAccessTokenStorageMode())
            .thenReturn(AccessTokenStorageMode.PLAIN);

        // when
        instance.issueAdminAccessToken(
            OWNER_ID,
            AccessTokenType.ACCESS_TOKEN.toString(),
            AccessTokenStatus.ACTIVATED.toString(),
            1,
            TimeUnit.DAYS,
            true
        );

        // then
        ArgumentCaptor<AdminAccessToken> captor =
            ArgumentCaptor.forClass(AdminAccessToken.class);
        verify(accessTokenRepository, times(1)).save(captor.capture());
        Asserts.assertEquals(captor.getValue().getToken(), RAW_TOKEN);
    }

    @Test
    public void lookupHashedTokenTest() {
        // given
        AdminAccessToken entity = newAdminAccessToken(HASHED_TOKEN);
        when(
            accessTokenRepository.findByTokenIn(
                Arrays.asList(HASHED_TOKEN, RAW_TOKEN)
            )
        ).thenReturn(Collections.singletonList(entity));

        // when
        Long ownerId = instance.getAdminIdByAccessToken(
            RAW_TOKEN,
            Collections.singleton(AccessTokenType.ACCESS_TOKEN.toString())
        );
        AdminAccessTokenModel model = instance.getAdminAccessTokenByAccessToken(RAW_TOKEN);

        // then
        Asserts.assertEquals(ownerId, OWNER_ID);
        Asserts.assertEquals(model.getAccessToken(), RAW_TOKEN);
    }

    @Test
    public void lookupLegacyRawTokenTest() {
        // given
        AdminAccessToken entity = newAdminAccessToken(RAW_TOKEN);
        when(
            accessTokenRepository.findByTokenIn(
                Arrays.asList(HASHED_TOKEN, RAW_TOKEN)
            )
        ).thenReturn(Collections.singletonList(entity));

        // when
        Long ownerId = instance.getAdminIdByAccessToken(
            RAW_TOKEN,
            Collections.singleton(AccessTokenType.ACCESS_TOKEN.toString())
        );

        // then
        Asserts.assertEquals(ownerId, OWNER_ID);
        Asserts.assertEquals(entity.getToken(), RAW_TOKEN);
        verify(accessTokenRepository, never()).save(any(AdminAccessToken.class));
    }

    @Test
    public void lookupPrefersHashedTokenTest() {
        // given
        AdminAccessToken rawEntity = newAdminAccessToken(RAW_TOKEN);
        rawEntity.setAdminId(OWNER_ID + 1);
        AdminAccessToken hashedEntity = newAdminAccessToken(HASHED_TOKEN);
        when(
            accessTokenRepository.findByTokenIn(
                Arrays.asList(HASHED_TOKEN, RAW_TOKEN)
            )
        ).thenReturn(Arrays.asList(rawEntity, hashedEntity));

        // when
        Long ownerId = instance.getAdminIdByAccessToken(
            RAW_TOKEN,
            Collections.singleton(AccessTokenType.ACCESS_TOKEN.toString())
        );

        // then
        Asserts.assertEquals(ownerId, OWNER_ID);
    }

    @Test
    public void lookupBlankTokenTest() {
        // given
        // when
        AdminAccessTokenModel model = instance.getAdminAccessTokenByAccessToken("");

        // then
        Asserts.assertNull(model);
        verifyNoMoreInteractions(accessTokenRepository);
    }

    private static AdminAccessToken newAdminAccessToken(String token) {
        AdminAccessToken entity = new AdminAccessToken();
        entity.setId(1L);
        entity.setAdminId(OWNER_ID);
        entity.setToken(token);
        entity.setTokenType(AccessTokenType.ACCESS_TOKEN.toString());
        entity.setStatus(AccessTokenStatus.ACTIVATED.toString());
        entity.setCreatedAt(LocalDateTime.now());
        entity.setExpiredAt(LocalDateTime.now().plusDays(1));
        return entity;
    }
}
