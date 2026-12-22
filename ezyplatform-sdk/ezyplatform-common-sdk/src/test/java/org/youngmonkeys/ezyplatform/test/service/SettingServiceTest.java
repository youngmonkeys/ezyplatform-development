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

import com.tvd12.ezyfox.function.EzyExceptionFunction;
import com.tvd12.test.assertion.Asserts;
import com.tvd12.test.util.RandomUtil;
import org.testng.annotations.Test;
import org.youngmonkeys.ezyplatform.constant.CommonConstants;
import org.youngmonkeys.ezyplatform.entity.AccessTokenStorageMode;
import org.youngmonkeys.ezyplatform.model.SettingValueDataTypeModel;
import org.youngmonkeys.ezyplatform.service.SettingService;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public class SettingServiceTest {

    @Test
    public void getAccessTokenStorageModeTest() {
        // given
        InternalSettingService internalSettingService = new InternalSettingService();

        // when
        AccessTokenStorageMode defaultMode =
            internalSettingService.getAccessTokenStorageMode();
        internalSettingService.settingValues.put(
            CommonConstants.SETTING_NAME_ACCESS_TOKEN_STORAGE_MODE,
            "PLAIN"
        );
        AccessTokenStorageMode plainMode =
            internalSettingService.getAccessTokenStorageMode();
        internalSettingService.settingValues.put(
            CommonConstants.SETTING_NAME_ACCESS_TOKEN_STORAGE_MODE,
            "invalid"
        );
        AccessTokenStorageMode invalidMode =
            internalSettingService.getAccessTokenStorageMode();

        // then
        Asserts.assertEquals(defaultMode, AccessTokenStorageMode.HASH);
        Asserts.assertEquals(plainMode, AccessTokenStorageMode.PLAIN);
        Asserts.assertEquals(invalidMode, AccessTokenStorageMode.HASH);
    }

    @Test
    public void resolveAdminUriTest() {
        // given
        String uri = RandomUtil.randomShortAlphabetString();
        String fullUri = "https://" + RandomUtil.randomShortAlphabetString() + ".com";
        InternalSettingService internalSettingService = new InternalSettingService();

        // when
        String actual = internalSettingService.resolveAdminUri(uri);
        String fullUriActual = internalSettingService.resolveAdminUri(fullUri);

        // then
        String expectation = CommonConstants.DEFAULT_ADMIN_URL + "/" + uri;
        Asserts.assertEquals(actual, expectation);
        Asserts.assertEquals(fullUriActual, fullUri);
    }

    @Test
    public void resolveWebUriTest() {
        // given
        String uri = RandomUtil.randomShortAlphabetString();
        String fullUri = "https://" + RandomUtil.randomShortAlphabetString() + ".com";
        InternalSettingService internalSettingService = new InternalSettingService();

        // when
        String actual = internalSettingService.resolveWebUri(uri);
        String fullUriActual = internalSettingService.resolveWebUri(fullUri);

        // then
        String expectation = CommonConstants.DEFAULT_WEB_URL + "/" + uri;
        Asserts.assertEquals(actual, expectation);
        Asserts.assertEquals(fullUriActual, fullUri);
    }

    @Test
    public void getMaxDiskUsagePercentageWhenNotSetShouldReturnDefaultTest() {
        // given
        InternalSettingService internalSettingService = new InternalSettingService();

        // when
        int actual = internalSettingService.getMaxDiskUsagePercentage();

        // then
        Asserts.assertEquals(actual, 95);
        Asserts.assertEquals(
            actual,
            CommonConstants.DEFAULT_MAX_DISK_USAGE_PERCENTAGE
        );
    }

    @Test
    public void getMaxDiskUsagePercentageWhenSetShouldReturnSavedValueTest() {
        // given
        InternalSettingService internalSettingService = new InternalSettingService();
        internalSettingService.settingValues.put(
            CommonConstants.SETTING_NAME_MAX_DISK_USAGE_PERCENTAGE,
            "80"
        );

        // when
        int actual = internalSettingService.getMaxDiskUsagePercentage();

        // then
        Asserts.assertEquals(actual, 80);
    }

    @Test
    public void getMaxDiskUsagePercentageWhenZeroShouldMeanUnlimitedTest() {
        // given
        InternalSettingService internalSettingService = new InternalSettingService();
        internalSettingService.settingValues.put(
            CommonConstants.SETTING_NAME_MAX_DISK_USAGE_PERCENTAGE,
            "0"
        );

        // when
        int actual = internalSettingService.getMaxDiskUsagePercentage();

        // then
        Asserts.assertEquals(actual, 0);
    }

    @Test
    public void getMaxDiskUsagePercentageWhenBoundaryShouldKeepValueTest() {
        // given
        InternalSettingService internalSettingService = new InternalSettingService();
        internalSettingService.settingValues.put(
            CommonConstants.SETTING_NAME_MAX_DISK_USAGE_PERCENTAGE,
            "100"
        );

        // when
        int actual = internalSettingService.getMaxDiskUsagePercentage();

        // then
        Asserts.assertEquals(actual, 100);
    }

    @Test
    public void getMaxDiskUsagePercentageWhenOutOfRangeShouldReturnDefaultTest() {
        // given
        InternalSettingService internalSettingService = new InternalSettingService();

        for (String value : new String[] {"-1", "101", "1000"}) {
            internalSettingService.settingValues.put(
                CommonConstants.SETTING_NAME_MAX_DISK_USAGE_PERCENTAGE,
                value
            );

            // when
            int actual = internalSettingService.getMaxDiskUsagePercentage();

            // then
            Asserts.assertEquals(actual, 95);
        }
    }

    @Test
    public void getMaxDiskUsagePercentageWhenNotNumberShouldReturnDefaultTest() {
        // given
        InternalSettingService internalSettingService = new InternalSettingService();
        internalSettingService.settingValues.put(
            CommonConstants.SETTING_NAME_MAX_DISK_USAGE_PERCENTAGE,
            "ninety"
        );

        // when
        int actual = internalSettingService.getMaxDiskUsagePercentage();

        // then
        Asserts.assertEquals(actual, 95);
    }

    private static class InternalSettingService implements SettingService {

        private final Map<String, String> settingValues = new HashMap<>();

        @Override
        public void watchLastUpdatedTime(
            String settingName,
            int periodInSecond,
            Runnable onLastUpdatedTimeChange,
            boolean callImmediately
        ) {}

        @Override
        public void watchLastUpdatedTimeAndCache(
            String settingName,
            int periodInSecond
        ) {}

        @Override
        public void addValueConverter(
            String settingName,
            EzyExceptionFunction<String, Object> converter
        ) {}

        @Override
        public void scheduleCacheValue(String settingName, int periodInSecond) {}

        @Override
        public String getDecryptionValue(String settingName) {
            return null;
        }

        @Override
        public <T> T getCachedValue(String settingName, T defaultValue) {
            return null;
        }

        @Override
        public Optional<String> getSettingValue(String settingName) {
            return Optional.ofNullable(settingValues.get(settingName));
        }

        @Override
        public Map<String, String> getSettingValueMapByNames(
            Collection<String> names
        ) {
            return Collections.emptyMap();
        }

        @Override
        public Map<String, SettingValueDataTypeModel> getSettingValueDataTypeMapByNames(
            Collection<String> names
        ) {
            return Collections.emptyMap();
        }

        @Override
        public long getMaxUploadFileSize() {
            return 0;
        }

        @Override
        public Set<String> getAcceptedMediaMimeTypes() {
            return null;
        }

        @Override
        public String decryptValue(String encryptedSettingValue) {
            return null;
        }

        @Override
        public <T> T getObjectValue(String settingName, Class<T> objectType) {
            return null;
        }

        @Override
        public Map<Object, Object> getLocalSettings() {
            return Collections.emptyMap();
        }

        @Override
        public String getLocalSettingTextValue(String settingName) {
            return "";
        }

        @Override
        public <T> T getLocalSettingValue(
            String settingName,
            Class<T> outputType,
            T defaultValue
        ) {
            return null;
        }
    }
}
