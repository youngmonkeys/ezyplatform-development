/*
 * Copyright 2025 youngmonkeys.org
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

import com.tvd12.ezyfox.function.EzyExceptionFunction;
import com.tvd12.test.assertion.Asserts;
import org.mockito.ArgumentCaptor;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import org.youngmonkeys.ezyplatform.manager.MediaStatusManager;
import org.youngmonkeys.ezyplatform.service.SettingService;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import static org.mockito.Mockito.any;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

public class MediaStatusManagerTest {

    private SettingService settingService;
    private MediaStatusManager instance;
    private static final String SETTING_NAME = "test_additional_public_media_statuses";

    @BeforeMethod
    public void setUp() {
        settingService = mock(SettingService.class);
        instance = new MediaStatusManager(
            settingService,
            SETTING_NAME,
            Arrays.asList("ADDED", "ARCHIVED")
        );
        verify(settingService, times(1)).addValueConverter(
            eq(SETTING_NAME),
            any()
        );
        verify(settingService, times(1)).scheduleCacheValue(SETTING_NAME);
    }

    @AfterMethod
    public void verifyAll() {
        verifyNoMoreInteractions(settingService);
    }

    @Test
    public void defaultStatusesArePublicTest() {
        // given
        mockAdditionalStatuses(Collections.emptySet());

        // when
        // then
        Asserts.assertTrue(instance.isPublicStatus("ADDED"));
        Asserts.assertTrue(instance.isPublicStatus("ARCHIVED"));
        verify(settingService, times(0)).getCachedValue(
            eq(SETTING_NAME),
            any()
        );
    }

    @Test
    public void statusNotInDefaultNorAdditionalIsNotPublicTest() {
        // given
        mockAdditionalStatuses(Collections.singleton("PROTECTED"));

        // when
        boolean actual = instance.isPublicStatus("DELETED");

        // then
        Asserts.assertFalse(actual);
        verifyGetAdditionalStatuses(1);
    }

    @Test
    public void blankStatusIsNotPublicTest() {
        // given
        // when
        // then
        Asserts.assertFalse(instance.isPublicStatus(null));
        Asserts.assertFalse(instance.isPublicStatus(""));
        Asserts.assertFalse(instance.isPublicStatus(" "));
    }

    @Test
    public void additionalStatusFromSettingIsPublicTest() {
        // given
        mockAdditionalStatuses(Collections.singleton("PROTECTED"));

        // when
        boolean actual = instance.isPublicStatus("PROTECTED");

        // then
        Asserts.assertTrue(actual);
        verifyGetAdditionalStatuses(1);
    }

    @Test
    public void addedPublicStatusIsPublicWithoutSettingTest() {
        // given
        instance.addPublicStatuses("PUBLISHED", "SHARED");

        // when
        // then
        Asserts.assertTrue(instance.isPublicStatus("PUBLISHED"));
        Asserts.assertTrue(instance.isPublicStatus("SHARED"));
    }

    @Test
    public void getPublicStatusesCombinesDefaultAndAdditionalTest() {
        // given
        mockAdditionalStatuses(
            new HashSet<>(Arrays.asList("PROTECTED", "ADDED"))
        );

        // when
        Set<String> actual = instance.getPublicStatuses();

        // then
        Asserts.assertEquals(
            actual,
            new HashSet<>(Arrays.asList("ADDED", "ARCHIVED", "PROTECTED"))
        );
        verifyGetAdditionalStatuses(1);
    }

    @Test
    public void getPublicStatusesDoesNotExposeInternalSetTest() {
        // given
        mockAdditionalStatuses(Collections.emptySet());

        // when
        instance.getPublicStatuses().add("DELETED");

        // then
        Asserts.assertFalse(instance.isPublicStatus("DELETED"));
        verifyGetAdditionalStatuses(2);
    }

    @Test
    public void getSortedPublicStatusesTest() {
        // given
        mockAdditionalStatuses(
            new HashSet<>(Arrays.asList("PROTECTED", "ARCHIVED"))
        );

        // when
        // then
        Asserts.assertEquals(
            instance.getSortedPublicStatuses(),
            new ArrayList<>(Arrays.asList("ADDED", "ARCHIVED", "PROTECTED"))
        );
        verifyGetAdditionalStatuses(1);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    @Test
    public void settingValueConverterParsesCommaSeparatedStatusesTest() throws Exception {
        // given
        SettingService settingService = mock(SettingService.class);
        new MediaStatusManager(
            settingService,
            SETTING_NAME,
            Collections.singletonList("ADDED")
        );
        ArgumentCaptor<EzyExceptionFunction> converterCaptor =
            ArgumentCaptor.forClass(EzyExceptionFunction.class);
        verify(settingService, times(1)).addValueConverter(
            eq(SETTING_NAME),
            converterCaptor.capture()
        );

        // when
        Object actual = converterCaptor
            .getValue()
            .apply("PROTECTED, SHARED");

        // then
        Asserts.assertEquals(
            actual,
            new HashSet<>(Arrays.asList("PROTECTED", "SHARED"))
        );
    }

    private void mockAdditionalStatuses(Set<String> statuses) {
        when(
            settingService.<Set<String>>getCachedValue(
                eq(SETTING_NAME),
                eq(Collections.emptySet())
            )
        ).thenReturn(statuses);
    }

    private void verifyGetAdditionalStatuses(int times) {
        verify(settingService, times(times)).getCachedValue(
            SETTING_NAME,
            Collections.emptySet()
        );
    }
}
