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
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import org.youngmonkeys.ezyplatform.entity.AccessTokenStatus;
import org.youngmonkeys.ezyplatform.manager.ConnectorAccessTokenHolder;
import org.youngmonkeys.ezyplatform.model.AdminAccessTokenModel;
import org.youngmonkeys.ezyplatform.service.DefaultAdminService;
import org.youngmonkeys.ezyplatform.time.ClockProxy;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

public class ConnectorAccessTokenHolderTest {

    private LocalDateTime now;
    private ClockProxy clock;
    private DefaultAdminService adminService;
    private ConnectorAccessTokenHolder instance;

    private static final long ADMIN_ID = 50L;
    private static final long NOW = 1_000_000L;
    private static final long DAY = TimeUnit.DAYS.toMillis(1);
    private static final String TOKEN_TYPE = "SOCKET_TOKEN";

    @BeforeMethod
    public void setup() {
        now = LocalDateTime.now();
        clock = mock(ClockProxy.class);
        when(clock.nowDateTime()).thenReturn(now);
        when(clock.toTimestamp(now)).thenReturn(NOW);
        adminService = mock(DefaultAdminService.class);
        instance = new ConnectorAccessTokenHolder(
            clock,
            adminService,
            TOKEN_TYPE,
            () -> 7L
        );
    }

    @Test
    public void issueOnceAndReuseTest() {
        // given
        mockIssue(newToken("a", NOW, NOW + 7 * DAY));

        // when
        String first = instance.getAccessToken(ADMIN_ID);
        String second = instance.getAccessToken(ADMIN_ID);

        // then
        Asserts.assertEquals(first, "a");
        Asserts.assertEquals(second, "a");
        verify(adminService, times(1)).issueAdminAccessToken(
            ADMIN_ID,
            TOKEN_TYPE,
            AccessTokenStatus.ACTIVATED.toString(),
            7L,
            TimeUnit.DAYS,
            true
        );
        verify(adminService, never()).removeAdminAccessToken(anyLong(), anyString());
    }

    @Test
    public void rotateAfterHalfLifetimeAndRemoveOldTokenTest() {
        // given
        mockIssue(
            newToken("a", NOW - 4 * DAY, NOW + 3 * DAY),
            newToken("b", NOW, NOW + 7 * DAY)
        );

        // when
        String first = instance.getAccessToken(ADMIN_ID);
        String second = instance.getAccessToken(ADMIN_ID);

        // then
        Asserts.assertEquals(first, "a");
        Asserts.assertEquals(second, "b");
        verify(adminService, times(1)).removeAdminAccessToken(ADMIN_ID, "a");
    }

    @Test
    public void rotateWithoutRemovingOldTokenTest() {
        // given
        ConnectorAccessTokenHolder keepOldInstance = new ConnectorAccessTokenHolder(
            clock,
            adminService,
            TOKEN_TYPE,
            () -> 7L,
            false
        );
        mockIssue(
            newToken("a", NOW - 4 * DAY, NOW + 3 * DAY),
            newToken("b", NOW, NOW + 7 * DAY)
        );

        // when
        keepOldInstance.getAccessToken(ADMIN_ID);
        String actual = keepOldInstance.getAccessToken(ADMIN_ID);

        // then
        Asserts.assertEquals(actual, "b");
        verify(adminService, never()).removeAdminAccessToken(anyLong(), anyString());
    }

    @Test
    public void invalidateRemovesTokenAndIssuesNewOneTest() {
        // given
        mockIssue(
            newToken("a", NOW, NOW + 7 * DAY),
            newToken("b", NOW, NOW + 7 * DAY)
        );
        instance.getAccessToken(ADMIN_ID);

        // when
        instance.invalidate();
        String actual = instance.getAccessToken(ADMIN_ID);

        // then
        Asserts.assertEquals(actual, "b");
        verify(adminService, times(1)).removeAdminAccessToken(ADMIN_ID, "a");
        verify(adminService, never()).removeAdminAccessToken(ADMIN_ID, "b");
    }

    @Test
    public void invalidateWithoutTokenTest() {
        // given
        // when
        instance.invalidate();

        // then
        verify(adminService, never()).removeAdminAccessToken(anyLong(), anyString());
    }

    private void mockIssue(
        AdminAccessTokenModel first,
        AdminAccessTokenModel... others
    ) {
        when(
            adminService.issueAdminAccessToken(
                ADMIN_ID,
                TOKEN_TYPE,
                AccessTokenStatus.ACTIVATED.toString(),
                7L,
                TimeUnit.DAYS,
                true
            )
        ).thenReturn(first, others);
    }

    private static AdminAccessTokenModel newToken(
        String accessToken,
        long createdAt,
        long expiredAt
    ) {
        return AdminAccessTokenModel.builder()
            .adminId(ADMIN_ID)
            .accessToken(accessToken)
            .createdAtTimestamp(createdAt)
            .expiredAtTimestamp(expiredAt)
            .build();
    }
}
