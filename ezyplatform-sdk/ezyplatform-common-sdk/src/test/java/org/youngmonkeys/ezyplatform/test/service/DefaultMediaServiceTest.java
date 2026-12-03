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

package org.youngmonkeys.ezyplatform.test.service;

import com.tvd12.test.assertion.Asserts;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import org.youngmonkeys.ezyplatform.converter.DefaultEntityToModelConverter;
import org.youngmonkeys.ezyplatform.converter.DefaultModelToEntityConverter;
import org.youngmonkeys.ezyplatform.converter.DefaultResultToModelConverter;
import org.youngmonkeys.ezyplatform.manager.FileSystemManager;
import org.youngmonkeys.ezyplatform.repo.MediaRepository;
import org.youngmonkeys.ezyplatform.service.DataMetaService;
import org.youngmonkeys.ezyplatform.service.DefaultMediaService;
import org.youngmonkeys.ezyplatform.service.UniqueDataService;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.META_KEY_ACCESS_TO_OWNER_ONLY;
import static org.youngmonkeys.ezyplatform.constant.CommonTableNames.TABLE_NAME_MEDIA;

public class DefaultMediaServiceTest {

    private DataMetaService dataMetaService;
    private DefaultMediaService instance;

    @BeforeMethod
    public void setUp() {
        dataMetaService = mock(DataMetaService.class);
        instance = new DefaultMediaService(
            mock(FileSystemManager.class),
            dataMetaService,
            mock(UniqueDataService.class),
            mock(MediaRepository.class),
            mock(DefaultEntityToModelConverter.class),
            mock(DefaultModelToEntityConverter.class),
            mock(DefaultResultToModelConverter.class)
        );
    }

    @AfterMethod
    public void verifyAll() {
        verifyNoMoreInteractions(dataMetaService);
    }

    @Test
    public void getAccessToOwnerOnlyMediaIdsShouldKeepOnlyTrueValuesTest() {
        // given
        List<Long> mediaIds = Arrays.asList(1L, 2L, 3L, 4L, 5L);
        Map<Long, String> metaValues = new HashMap<>();
        metaValues.put(1L, "true");
        metaValues.put(2L, "false");
        metaValues.put(3L, "TRUE");
        metaValues.put(4L, "yes");
        when(
            dataMetaService.getDataMetaValueMapByDataIds(
                TABLE_NAME_MEDIA,
                mediaIds,
                META_KEY_ACCESS_TO_OWNER_ONLY
            )
        ).thenReturn(metaValues);

        // when
        Set<Long> actual = instance.getAccessToOwnerOnlyMediaIds(mediaIds);

        // then
        Asserts.assertEquals(actual, new HashSet<>(Arrays.asList(1L, 3L)));
        verify(dataMetaService).getDataMetaValueMapByDataIds(
            TABLE_NAME_MEDIA,
            mediaIds,
            META_KEY_ACCESS_TO_OWNER_ONLY
        );
    }

    @Test
    public void getAccessToOwnerOnlyMediaIdsWhenEmptyShouldNotQueryTest() {
        // given
        // when
        Set<Long> actual = instance.getAccessToOwnerOnlyMediaIds(
            Collections.emptyList()
        );

        // then
        Asserts.assertTrue(actual.isEmpty());
    }

    @Test
    public void getAccessToOwnerOnlyMediaIdsShouldMatchSingleMediaCheckTest() {
        // given
        List<Long> mediaIds = Arrays.asList(1L, 2L);
        Map<Long, String> metaValues = new HashMap<>();
        metaValues.put(1L, "true");
        metaValues.put(2L, "false");
        when(
            dataMetaService.getDataMetaValueMapByDataIds(
                TABLE_NAME_MEDIA,
                mediaIds,
                META_KEY_ACCESS_TO_OWNER_ONLY
            )
        ).thenReturn(metaValues);
        for (Long mediaId : mediaIds) {
            when(
                dataMetaService.getLatestMetaValueByDataIdAndMetaKey(
                    TABLE_NAME_MEDIA,
                    mediaId,
                    META_KEY_ACCESS_TO_OWNER_ONLY
                )
            ).thenReturn(metaValues.get(mediaId));
        }

        // when
        Set<Long> actual = instance.getAccessToOwnerOnlyMediaIds(mediaIds);

        // then
        for (Long mediaId : mediaIds) {
            Asserts.assertEquals(
                actual.contains(mediaId),
                instance.isAccessToOwnerOnlyByMediaId(mediaId)
            );
            verify(dataMetaService).getLatestMetaValueByDataIdAndMetaKey(
                TABLE_NAME_MEDIA,
                mediaId,
                META_KEY_ACCESS_TO_OWNER_ONLY
            );
        }
        verify(dataMetaService).getDataMetaValueMapByDataIds(
            TABLE_NAME_MEDIA,
            mediaIds,
            META_KEY_ACCESS_TO_OWNER_ONLY
        );
    }
}
