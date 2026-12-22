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

import org.youngmonkeys.ezyplatform.entity.AccessTokenStatus;
import org.youngmonkeys.ezyplatform.model.AdminAccessTokenModel;
import org.youngmonkeys.ezyplatform.service.DefaultAdminService;
import org.youngmonkeys.ezyplatform.time.ClockProxy;

import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

public class ConnectorAccessTokenHolder {

    private final ClockProxy clock;
    private final DefaultAdminService adminService;
    private final String tokenType;
    private final LongSupplier tokenExpiredTimeInDaySupplier;
    private final boolean removeOldAccessToken;
    private AdminAccessTokenModel accessToken;

    public ConnectorAccessTokenHolder(
        ClockProxy clock,
        DefaultAdminService adminService,
        String tokenType,
        LongSupplier tokenExpiredTimeInDaySupplier
    ) {
        this(
            clock,
            adminService,
            tokenType,
            tokenExpiredTimeInDaySupplier,
            true
        );
    }

    public ConnectorAccessTokenHolder(
        ClockProxy clock,
        DefaultAdminService adminService,
        String tokenType,
        LongSupplier tokenExpiredTimeInDaySupplier,
        boolean removeOldAccessToken
    ) {
        this.clock = clock;
        this.adminService = adminService;
        this.tokenType = tokenType;
        this.tokenExpiredTimeInDaySupplier = tokenExpiredTimeInDaySupplier;
        this.removeOldAccessToken = removeOldAccessToken;
    }

    public synchronized String getAccessToken(long adminId) {
        AdminAccessTokenModel current = accessToken;
        if (current != null
            && current.getAdminId() == adminId
            && !needToRotate(current)
        ) {
            return current.getAccessToken();
        }
        AdminAccessTokenModel issued = adminService.issueAdminAccessToken(
            adminId,
            tokenType,
            AccessTokenStatus.ACTIVATED.toString(),
            tokenExpiredTimeInDaySupplier.getAsLong(),
            TimeUnit.DAYS,
            true
        );
        if (removeOldAccessToken) {
            removeAccessToken(current);
        }
        accessToken = issued;
        return issued.getAccessToken();
    }

    public synchronized void invalidate() {
        removeAccessToken(accessToken);
        accessToken = null;
    }

    private boolean needToRotate(AdminAccessTokenModel model) {
        long now = clock.toTimestamp(clock.nowDateTime());
        long expiredAt = model.getExpiredAtTimestamp();
        long createdAt = model.getCreatedAtTimestamp();
        if (createdAt <= 0 || createdAt >= expiredAt) {
            return now >= expiredAt;
        }
        return now >= createdAt + (expiredAt - createdAt) / 2;
    }

    private void removeAccessToken(AdminAccessTokenModel model) {
        if (model != null) {
            adminService.removeAdminAccessToken(
                model.getAdminId(),
                model.getAccessToken()
            );
        }
    }
}
