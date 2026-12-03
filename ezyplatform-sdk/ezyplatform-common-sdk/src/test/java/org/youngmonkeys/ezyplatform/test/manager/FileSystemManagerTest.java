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

import com.tvd12.test.assertion.Asserts;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import org.youngmonkeys.ezyplatform.manager.FileSystemManager;

import java.io.File;
import java.nio.file.Files;

public class FileSystemManagerTest {

    private File homeFolder;
    private FileSystemManager instance;

    private static final double PERCENTAGE_DELTA = 1D;

    @BeforeMethod
    public void setup() throws Exception {
        homeFolder = Files.createTempDirectory("ezyplatform-home-").toFile();
        String homePath = homeFolder.toString();
        instance = () -> homePath;
    }

    @AfterMethod
    public void tearDown() {
        homeFolder.delete();
    }

    @Test
    public void getDiskTotalSpaceShouldBeSizeOfPartitionContainingHomeTest() {
        // given
        long expectedTotalSpace = homeFolder.getTotalSpace();

        // when
        long actual = instance.getDiskTotalSpace();

        // then
        Asserts.assertTrue(actual > 0L);
        Asserts.assertEquals(actual, expectedTotalSpace);
    }

    @Test
    public void usedAndFreeSpaceShouldNotExceedTotalSpaceTest() {
        // given
        long totalSpace = instance.getDiskTotalSpace();

        // when
        long usedSpace = instance.getDiskUsedSpace();
        long freeSpace = instance.getDiskFreeSpace();

        // then
        Asserts.assertTrue(usedSpace >= 0L);
        Asserts.assertTrue(usedSpace <= totalSpace);
        Asserts.assertTrue(freeSpace >= 0L);
        Asserts.assertTrue(freeSpace <= totalSpace);
        Asserts.assertTrue(usedSpace + freeSpace <= totalSpace);
    }

    @Test
    public void getDiskUsedPercentageShouldBeUsedSpaceOverTotalSpaceTest() {
        // given
        long totalSpace = instance.getDiskTotalSpace();
        long usedSpace = instance.getDiskUsedSpace();
        double expectedPercentage = usedSpace * 100D / totalSpace;

        // when
        double actual = instance.getDiskUsedPercentage();

        // then
        Asserts.assertTrue(actual >= 0D);
        Asserts.assertTrue(actual <= 100D);
        Asserts.assertTrue(Math.abs(actual - expectedPercentage) < PERCENTAGE_DELTA);
    }

    @Test
    public void getDiskUsedPercentageWithAdditionalSizeShouldAddItsPercentageTest() {
        // given
        long totalSpace = instance.getDiskTotalSpace();
        long additionalSize = totalSpace / 10;
        double currentPercentage = instance.getDiskUsedPercentage();

        // when
        double actual = instance.getDiskUsedPercentage(additionalSize);

        // then
        double expectedPercentage = currentPercentage
            + additionalSize * 100D / totalSpace;
        Asserts.assertTrue(Math.abs(actual - expectedPercentage) < PERCENTAGE_DELTA);
        Asserts.assertTrue(actual > currentPercentage);
    }

    @Test
    public void getDiskUsedPercentageWhenAdditionalSizeFillsDiskShouldBeOverHundredTest() {
        // given
        long totalSpace = instance.getDiskTotalSpace();

        // when
        double actual = instance.getDiskUsedPercentage(totalSpace);

        // then
        Asserts.assertTrue(actual >= 100D);
    }

    @Test
    public void getDiskUsedPercentageWhenAdditionalSizeNegativeShouldIgnoreItTest() {
        // given
        long totalSpace = instance.getDiskTotalSpace();
        double currentPercentage = instance.getDiskUsedPercentage();

        // when
        double actual = instance.getDiskUsedPercentage(-totalSpace);

        // then
        Asserts.assertTrue(actual >= 0D);
        Asserts.assertTrue(Math.abs(actual - currentPercentage) < PERCENTAGE_DELTA);
    }

    @Test
    public void diskSpaceWhenHomeNotExistsShouldBeZeroTest() {
        // given
        String notExistedHomePath = new File(
            homeFolder,
            "not-existed/child"
        ).toString();
        FileSystemManager notExistedHomeInstance = () -> notExistedHomePath;

        // when
        long totalSpace = notExistedHomeInstance.getDiskTotalSpace();
        long usedSpace = notExistedHomeInstance.getDiskUsedSpace();
        long freeSpace = notExistedHomeInstance.getDiskFreeSpace();
        double usedPercentage = notExistedHomeInstance.getDiskUsedPercentage();
        double usedPercentageWithAdditionalSize = notExistedHomeInstance
            .getDiskUsedPercentage(1024L);

        // then
        Asserts.assertEquals(totalSpace, 0L);
        Asserts.assertEquals(usedSpace, 0L);
        Asserts.assertEquals(freeSpace, 0L);
        Asserts.assertEquals(usedPercentage, 0D);
        Asserts.assertEquals(usedPercentageWithAdditionalSize, 0D);
    }

    @Test
    public void diskSpaceWhenHomeBlankShouldUseCurrentFolderTest() {
        // given
        FileSystemManager blankHomeInstance = () -> "";
        long expectedTotalSpace = new File(".")
            .getAbsoluteFile()
            .getTotalSpace();

        // when
        long actual = blankHomeInstance.getDiskTotalSpace();

        // then
        Asserts.assertEquals(actual, expectedTotalSpace);
    }
}
