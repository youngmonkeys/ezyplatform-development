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

package org.youngmonkeys.ezyplatform.repo;

import com.tvd12.ezydata.database.EzyDatabaseRepository;
import com.tvd12.ezydata.database.annotation.EzyQuery;
import org.youngmonkeys.ezyplatform.entity.AdminAccessToken;

import java.util.Collection;
import java.util.List;

public interface AdminAccessTokenRepository
    extends EzyDatabaseRepository<Long, AdminAccessToken> {

    @Deprecated
    void deleteByToken(
        String accessToken
    );

    void deleteByTokenIn(
        Collection<String> tokens
    );

    void deleteByTokenInAndAdminId(
        Collection<String> tokens,
        long adminId
    );

    void deleteByTokenAndAdminId(
        String accessToken,
        long adminId
    );

    void deleteByAdminId(
        long adminId
    );

    void deleteByAdminIdIn(
        Collection<Long> adminIds
    );

    AdminAccessToken findByAdminIdAndTokenType(
        long adminId,
        String tokenType
    );

    @Deprecated
    AdminAccessToken findByToken(
        String accessToken
    );

    List<AdminAccessToken> findByTokenIn(
        Collection<String> tokens
    );

    @EzyQuery(
        "SELECT e FROM AdminAccessToken e " +
            "WHERE e.adminId = ?0 " +
            "AND e.tokenType = ?1 " +
            "ORDER BY e.id DESC"
    )
    AdminAccessToken findLatestByAdminIdAndTokenType(
        long adminId,
        String tokenType
    );
}
