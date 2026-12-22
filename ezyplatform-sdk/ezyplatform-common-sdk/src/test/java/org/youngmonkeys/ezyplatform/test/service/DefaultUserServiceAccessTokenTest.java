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
import org.youngmonkeys.ezyplatform.entity.UserAccessToken;
import org.youngmonkeys.ezyplatform.model.UserAccessTokenModel;
import org.youngmonkeys.ezyplatform.repo.UserAccessTokenRepository;
import org.youngmonkeys.ezyplatform.repo.UserRepository;
import org.youngmonkeys.ezyplatform.service.UserAccessTokenService;
import org.youngmonkeys.ezyplatform.service.DefaultUserService;
import org.youngmonkeys.ezyplatform.time.ClockProxy;
import org.youngmonkeys.ezyplatform.util.AccessTokens;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.mockito.Mockito.*;

public class DefaultUserServiceAccessTokenTest {

    private ClockProxy clock;
    private UserAccessTokenService accessTokenService;
    private UserAccessTokenRepository accessTokenRepository;
    private DefaultUserService instance;

    private static final long OWNER_ID = 100L;
    private static final String RAW_TOKEN = "0123456789abcdef0123456789abcdef";
    private static final String HASHED_TOKEN =
        AccessTokens.hashAccessToken(RAW_TOKEN);

    @BeforeMethod
    public void setup() {
        clock = mock(ClockProxy.class);
        when(clock.nowDateTime()).thenReturn(LocalDateTime.now());
        accessTokenService = mock(UserAccessTokenService.class);
        accessTokenRepository = mock(UserAccessTokenRepository.class);
        instance = new DefaultUserService(
            clock,
            accessTokenService,
            mock(UserRepository.class),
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
        UserAccessTokenModel actual = instance.issueUserAccessToken(
            OWNER_ID,
            AccessTokenType.SOCKET_TOKEN.toString(),
            AccessTokenStatus.ACTIVATED.toString(),
            1,
            TimeUnit.DAYS,
            true
        );

        // then
        Asserts.assertEquals(actual.getAccessToken(), RAW_TOKEN);
        ArgumentCaptor<UserAccessToken> captor =
            ArgumentCaptor.forClass(UserAccessToken.class);
        verify(accessTokenRepository, times(1)).save(captor.capture());
        Asserts.assertEquals(captor.getValue().getToken(), HASHED_TOKEN);
        Asserts.assertEquals(captor.getValue().getUserId(), OWNER_ID);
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
        UserAccessTokenModel actual = instance.issueUserAccessToken(
            OWNER_ID,
            AccessTokenType.SOCKET_TOKEN.toString(),
            AccessTokenStatus.ACTIVATED.toString(),
            1,
            TimeUnit.DAYS,
            false
        );

        // then
        Asserts.assertEquals(actual.getAccessToken(), RAW_TOKEN);
        ArgumentCaptor<UserAccessToken> captor =
            ArgumentCaptor.forClass(UserAccessToken.class);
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
        instance.issueUserAccessToken(
            OWNER_ID,
            AccessTokenType.ACCESS_TOKEN.toString(),
            AccessTokenStatus.ACTIVATED.toString(),
            1,
            TimeUnit.DAYS,
            true
        );

        // then
        ArgumentCaptor<UserAccessToken> captor =
            ArgumentCaptor.forClass(UserAccessToken.class);
        verify(accessTokenRepository, times(1)).save(captor.capture());
        Asserts.assertEquals(captor.getValue().getToken(), RAW_TOKEN);
    }

    @Test
    public void lookupHashedTokenTest() {
        // given
        UserAccessToken entity = newUserAccessToken(HASHED_TOKEN);
        when(
            accessTokenRepository.findByTokenIn(
                Arrays.asList(HASHED_TOKEN, RAW_TOKEN)
            )
        ).thenReturn(Collections.singletonList(entity));

        // when
        Long ownerId = instance.getUserIdByAccessToken(
            RAW_TOKEN,
            Collections.singleton(AccessTokenType.ACCESS_TOKEN.toString())
        );
        UserAccessTokenModel model = instance.getUserAccessTokenByAccessToken(RAW_TOKEN);

        // then
        Asserts.assertEquals(ownerId, OWNER_ID);
        Asserts.assertEquals(model.getAccessToken(), RAW_TOKEN);
    }

    @Test
    public void lookupLegacyRawTokenTest() {
        // given
        UserAccessToken entity = newUserAccessToken(RAW_TOKEN);
        when(
            accessTokenRepository.findByTokenIn(
                Arrays.asList(HASHED_TOKEN, RAW_TOKEN)
            )
        ).thenReturn(Collections.singletonList(entity));

        // when
        Long ownerId = instance.getUserIdByAccessToken(
            RAW_TOKEN,
            Collections.singleton(AccessTokenType.ACCESS_TOKEN.toString())
        );

        // then
        Asserts.assertEquals(ownerId, OWNER_ID);
        Asserts.assertEquals(entity.getToken(), RAW_TOKEN);
        verify(accessTokenRepository, never()).save(any(UserAccessToken.class));
    }

    @Test
    public void lookupPrefersHashedTokenTest() {
        // given
        UserAccessToken rawEntity = newUserAccessToken(RAW_TOKEN);
        rawEntity.setUserId(OWNER_ID + 1);
        UserAccessToken hashedEntity = newUserAccessToken(HASHED_TOKEN);
        when(
            accessTokenRepository.findByTokenIn(
                Arrays.asList(HASHED_TOKEN, RAW_TOKEN)
            )
        ).thenReturn(Arrays.asList(rawEntity, hashedEntity));

        // when
        Long ownerId = instance.getUserIdByAccessToken(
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
        UserAccessTokenModel model = instance.getUserAccessTokenByAccessToken("");

        // then
        Asserts.assertNull(model);
        verifyNoMoreInteractions(accessTokenRepository);
    }

    @Test
    public void newUserAccessTokenHashesAccessTokenTypeTest() {
        // given
        when(accessTokenService.generateAccessToken(OWNER_ID))
            .thenReturn(RAW_TOKEN);
        when(accessTokenService.getAccessTokenStorageMode())
            .thenReturn(AccessTokenStorageMode.HASH);

        // when
        UserAccessTokenModel accessTokenModel = instance.newUserAccessToken(
            OWNER_ID,
            AccessTokenType.ACCESS_TOKEN.toString(),
            1,
            TimeUnit.DAYS,
            AccessTokenStatus.ACTIVATED.toString()
        );
        UserAccessTokenModel socketTokenModel = instance.newUserAccessToken(
            OWNER_ID,
            AccessTokenType.SOCKET_TOKEN.toString(),
            1,
            TimeUnit.DAYS,
            AccessTokenStatus.ACTIVATED.toString()
        );

        // then
        Asserts.assertEquals(accessTokenModel.getAccessToken(), RAW_TOKEN);
        Asserts.assertEquals(socketTokenModel.getAccessToken(), RAW_TOKEN);
        ArgumentCaptor<UserAccessToken> captor =
            ArgumentCaptor.forClass(UserAccessToken.class);
        verify(accessTokenRepository, times(2)).save(captor.capture());
        Asserts.assertEquals(
            captor.getAllValues().get(0).getToken(),
            HASHED_TOKEN
        );
        Asserts.assertEquals(
            captor.getAllValues().get(1).getToken(),
            RAW_TOKEN
        );
    }

    @Test
    public void removeUserAccessTokenDeletesBothFormsTest() {
        // given
        List<String> lookupTokens = Arrays.asList(HASHED_TOKEN, RAW_TOKEN);

        // when
        instance.removeUserAccessToken(RAW_TOKEN);
        instance.removeUserAccessToken(OWNER_ID, RAW_TOKEN);
        instance.removeUserAccessToken((String) null);
        instance.removeUserAccessToken(OWNER_ID, "");

        // then
        verify(accessTokenRepository, times(1)).deleteByTokenIn(lookupTokens);
        verify(accessTokenRepository, times(1))
            .deleteByTokenInAndUserId(lookupTokens, OWNER_ID);
        verifyNoMoreInteractions(accessTokenRepository);
    }

    private static UserAccessToken newUserAccessToken(String token) {
        UserAccessToken entity = new UserAccessToken();
        entity.setId(1L);
        entity.setUserId(OWNER_ID);
        entity.setToken(token);
        entity.setTokenType(AccessTokenType.ACCESS_TOKEN.toString());
        entity.setStatus(AccessTokenStatus.ACTIVATED.toString());
        entity.setCreatedAt(LocalDateTime.now());
        entity.setExpiredAt(LocalDateTime.now().plusDays(1));
        return entity;
    }
}
