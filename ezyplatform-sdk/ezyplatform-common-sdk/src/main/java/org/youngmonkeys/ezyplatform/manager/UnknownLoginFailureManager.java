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

import org.youngmonkeys.ezyplatform.model.LoginFailuresModel;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public class UnknownLoginFailureManager {

    private final Map<String, LoginFailure> failureByUsername =
        new LinkedHashMap<String, LoginFailure>(16, 0.75F, true) {
            private static final long serialVersionUID = 5269826311872390517L;

            @Override
            protected boolean removeEldestEntry(
                Map.Entry<String, LoginFailure> eldest
            ) {
                return size() > MAX_SIZE;
            }
        };

    private static final int MAX_SIZE = 10000;
    private static final int MAX_USERNAME_LENGTH = 128;
    private static final long ONE_MINUTE = 60 * 1000L;

    public synchronized int getBlockDurationInMinutes(String username) {
        LoginFailure failure = failureByUsername.get(toKey(username));
        return failure == null
            ? 0
            : toMinutes(failure.blockedUntil - System.currentTimeMillis());
    }

    public synchronized LoginFailuresModel increaseLoginFailures(
        String username,
        int maxLoginFailures,
        int blockDurationInMinutes
    ) {
        if (maxLoginFailures <= 0) {
            return LoginFailuresModel.builder().build();
        }
        long now = System.currentTimeMillis();
        LoginFailure failure = failureByUsername.computeIfAbsent(
            toKey(username),
            k -> new LoginFailure()
        );
        int blockDuration = 0;
        if (now > failure.blockedUntil) {
            failure.count = failure.count >= maxLoginFailures
                ? 1
                : failure.count + 1;
            if (failure.count >= maxLoginFailures) {
                failure.blockedUntil = now
                    + blockDurationInMinutes * ONE_MINUTE;
                blockDuration = blockDurationInMinutes;
            }
        }
        return LoginFailuresModel.builder()
            .loginFailures(failure.count)
            .blockDuration(blockDuration)
            .maxLoginFailures(maxLoginFailures)
            .build();
    }

    private String toKey(String username) {
        String key = String.valueOf(username).trim().toLowerCase(Locale.ROOT);
        return key.length() > MAX_USERNAME_LENGTH
            ? key.substring(0, MAX_USERNAME_LENGTH)
            : key;
    }

    private int toMinutes(long duration) {
        return duration <= 0
            ? 0
            : (int) ((duration + ONE_MINUTE - 1) / ONE_MINUTE);
    }

    private static class LoginFailure {
        private int count;
        private long blockedUntil;
    }
}
