/* GENERATED SOURCE. DO NOT MODIFY. */
/*
 * Copyright (C) 2015 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.org.conscrypt.ct;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import static java.nio.charset.StandardCharsets.US_ASCII;
import static java.nio.charset.StandardCharsets.UTF_8;

import com.android.org.conscrypt.OpenSSLKey;
import com.android.org.conscrypt.metrics.NoopStatsLog;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.JUnit4;

import java.io.ByteArrayInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.PublicKey;
import java.security.cert.X509Certificate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Base64;
import java.util.function.Supplier;

/**
 * @hide This class is not part of the Android public SDK API
 */
@RunWith(JUnit4.class)
public class LogStoreImplTest {
    /** FakeStatsLog captures the events being reported */
    static class FakeStatsLog extends NoopStatsLog {
        public ArrayList<LogStore.State> states = new ArrayList<LogStore.State>();

        @Override
        public void updateCTLogListStatusChanged(LogStore logStore) {
            states.add(logStore.getState());
        }
    }

    Policy alwaysCompliantStorePolicy = new Policy() {
        @Override
        public boolean isLogStoreCompliant(LogStore store) {
            return true;
        }
        @Override
        public PolicyCompliance doesResultConformToPolicy(
                VerificationResult result, X509Certificate leaf) {
            return PolicyCompliance.COMPLY;
        }
    };

    Policy neverCompliantStorePolicy = new Policy() {
        @Override
        public boolean isLogStoreCompliant(LogStore store) {
            return false;
        }
        @Override
        public PolicyCompliance doesResultConformToPolicy(
                VerificationResult result, X509Certificate leaf) {
            return PolicyCompliance.COMPLY;
        }
    };

    /* Time supplier that can be set to any arbitrary time */
    static class TimeSupplier implements Supplier<Long> {
        private long value;

        TimeSupplier(long value) {
            this.value = value;
        }

        @Override
        public Long get() {
            return value;
        }

        public void set(long value) {
            this.value = value;
        }
    }

    // clang-format off
    static final String validLogList = "" +
"{" +
"  \"version\": \"1.1\"," +
"  \"log_list_timestamp\": 1704070861000," +
"  \"operators\": [" +
"    {" +
"      \"name\": \"Operator 1\"," +
"      \"email\": [\"ct@operator1.com\"]," +
"      \"logs\": [" +
"        {" +
"          \"description\": \"Operator 1 'Test2024' log\"," +
"          \"log_id\": \"7s3QZNXbGs7FXLedtM0TojKHRny87N7DUUhZRnEftZs=\"," +
"          \"key\": \"MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEHblsqctplMVc5ramA7vSuNxUQxcomQwGAVAdnWTAWUYr3MgDHQW0LagJ95lB7QT75Ve6JgT2EVLOFGU7L3YrwA==\"," +
"          \"url\": \"https://operator1.example.com/logs/test2024/\"," +
"          \"mmd\": 86400," +
"          \"state\": {" +
"            \"usable\": {" +
"              \"timestamp\": 1667328840000" +
"            }" +
"          }," +
"          \"temporal_interval\": {" +
"            \"start_inclusive\": 1704070861000," +
"            \"end_exclusive\": 1735693261000" +
"          }" +
"        }," +
"        {" +
"          \"description\": \"Operator 1 'Test2025' log\"," +
"          \"log_id\": \"TnWjJ1yaEMM4W2zU3z9S6x3w4I4bjWnAsfpksWKaOd8=\"," +
"          \"key\": \"MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEIIKh+WdoqOTblJji4WiH5AltIDUzODyvFKrXCBjw/Rab0/98J4LUh7dOJEY7+66+yCNSICuqRAX+VPnV8R1Fmg==\"," +
"          \"url\": \"https://operator1.example.com/logs/test2025/\"," +
"          \"mmd\": 86400," +
"          \"state\": {" +
"            \"usable\": {" +
"              \"timestamp\": 1700960461000" +
"            }" +
"          }," +
"          \"temporal_interval\": {" +
"            \"start_inclusive\": 1735693261000," +
"            \"end_exclusive\": 1751331661000" +
"          }" +
"        }" +
"      ]" +
"    }," +
"    {" +
"      \"name\": \"Operator 2\"," +
"      \"email\": [\"ct@operator2.com\"]," +
"      \"logs\": [" +
"        {" +
"          \"description\": \"Operator 2 'Test2024' Log\"," +
"          \"log_id\": \"2ra/az+1tiKfm8K7XGvocJFxbLtRhIU0vaQ9MEjX+6s=\"," +
"          \"key\": \"MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEd7Gbe4/mizX+OpIpLayKjVGKJfyTttegiyk3cR0zyswz6ii5H+Ksw6ld3Ze+9p6UJd02gdHrXSnDK0TxW8oVSA==\"," +
"          \"url\": \"https://operator2.example.com/logs/test2024/\"," +
"          \"mmd\": 86400," +
"          \"state\": {" +
"            \"usable\": {" +
"              \"timestamp\": 1669770061000" +
"            }" +
"          }," +
"          \"temporal_interval\": {" +
"            \"start_inclusive\": 1704070861000," +
"            \"end_exclusive\": 1735693261000" +
"          }" +
"        }" +
"      ]" +
"    }" +
"  ]" +
"}";
    // clang-format on

    Path grandParentDir;
    Path parentDir;
    Path logList;

    @After
    public void tearDown() throws Exception {
        if (logList != null) {
            Files.deleteIfExists(logList);
            Files.deleteIfExists(parentDir);
            Files.deleteIfExists(grandParentDir);
        }
    }

    @Test
    public void loadValidLogList_Succeeds() throws Exception {
        FakeStatsLog metrics = new FakeStatsLog();
        logList = writeLogList(validLogList);
        LogStore store = new LogStoreImpl(alwaysCompliantStorePolicy, logList, metrics);
        byte[] pem = ("-----BEGIN PUBLIC KEY-----\n"
                + "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEHblsqctplMVc5ramA7vSuNxUQxcomQwGAVAdnWTAWUYr"
                + "3MgDHQW0LagJ95lB7QT75Ve6JgT2EVLOFGU7L3YrwA=="
                + "\n-----END PUBLIC KEY-----\n")
                             .getBytes(US_ASCII);
        ByteArrayInputStream is = new ByteArrayInputStream(pem);
        LogInfo log1 =
                new LogInfo.Builder()
                        .setPublicKey(OpenSSLKey.fromPublicKeyPemInputStream(is).getPublicKey())
                        .setDescription("Operator 1 'Test2024' log")
                        .setUrl("https://operator1.example.com/logs/test2024/")
                        .setState(LogInfo.STATE_USABLE, 1667328840000L)
                        .setOperator("Operator 1")
                        .build();
        byte[] log1Id = Base64.getDecoder().decode("7s3QZNXbGs7FXLedtM0TojKHRny87N7DUUhZRnEftZs=");

        assertNull("A null logId should return null", store.getKnownLog(null));
        assertEquals("An existing logId should be returned", log1, store.getKnownLog(log1Id));
        assertEquals("One metric update should be emitted", 1, metrics.states.size());
        assertEquals("The metric update for log list state should be compliant",
                LogStore.State.COMPLIANT, metrics.states.get(0));
    }

    @Test
    public void loadMalformedLogList_Fails() throws Exception {
        FakeStatsLog metrics = new FakeStatsLog();
        String content = "}}";
        logList = writeLogList(content);
        LogStore store = new LogStoreImpl(alwaysCompliantStorePolicy, logList, metrics);

        assertEquals(
                "The log state should be malformed", LogStore.State.MALFORMED, store.getState());
        assertEquals("One metric update should be emitted", 1, metrics.states.size());
        assertEquals("The metric update for log list state should be malformed",
                LogStore.State.MALFORMED, metrics.states.get(0));
    }

    @Test
    public void loadMissingLogList_Fails() throws Exception {
        FakeStatsLog metrics = new FakeStatsLog();
        Path missingLogList = Paths.get("missing_dir", "missing_subdir", "does_not_exist_log_list");
        LogStore store = new LogStoreImpl(alwaysCompliantStorePolicy, missingLogList, metrics);

        assertEquals(
                "The log state should be not found", LogStore.State.NOT_FOUND, store.getState());
        assertEquals("One metric update should be emitted", 1, metrics.states.size());
        assertEquals("The metric update for log list state should be not found",
                LogStore.State.NOT_FOUND, metrics.states.get(0));
    }

    @Test
    public void loadMissingAndThenFoundLogList_LogListIsLoaded() throws Exception {
        FakeStatsLog metrics = new FakeStatsLog();
        // Allocate a temporary file path and delete it. We keep the temporary
        // path so that we can add a valid log list later on.
        logList = writeLogList("");
        Files.deleteIfExists(logList);
        Files.deleteIfExists(parentDir);
        Files.deleteIfExists(grandParentDir);
        TimeSupplier fakeTime = new TimeSupplier(0);
        PathWatcher watcher = new PathWatcher(logList, fakeTime);
        LogStore store = new LogStoreImpl(alwaysCompliantStorePolicy, logList, metrics, watcher);

        assertEquals(
                "The log state should be not found", LogStore.State.NOT_FOUND, store.getState());

        Files.createDirectory(grandParentDir);
        Files.createDirectory(parentDir);
        Files.write(logList, validLogList.getBytes());

        // 10ms < 2min, we should not check the log list yet.
        fakeTime.set(10);
        assertEquals(
                "The log state should be not found", LogStore.State.NOT_FOUND, store.getState());

        // 3min, the log list should be reloadable.
        fakeTime.set(3L * 60 * 1000);
        assertEquals(
                "The log state should be compliant", LogStore.State.COMPLIANT, store.getState());
    }

    @Test
    public void loadExistingAndThenRemovedLogList_LogListIsNotFound() throws Exception {
        FakeStatsLog metrics = new FakeStatsLog();
        logList = writeLogList(validLogList);
        TimeSupplier fakeTime = new TimeSupplier(0);
        PathWatcher watcher = new PathWatcher(logList, fakeTime);
        LogStore store = new LogStoreImpl(alwaysCompliantStorePolicy, logList, metrics, watcher);
        assertEquals("The log should be loaded", LogStore.State.COMPLIANT, store.getState());

        Files.delete(logList);

        inotifyWaitState(store, LogStore.State.NOT_FOUND);
        assertEquals(
                "The log should have been refreshed", LogStore.State.NOT_FOUND, store.getState());
    }

    @Test
    public void loadExistingLogListAndThenMoveDirectory_LogListIsNotFound() throws Exception {
        FakeStatsLog metrics = new FakeStatsLog();
        logList = writeLogList(validLogList);
        TimeSupplier fakeTime = new TimeSupplier(0);
        PathWatcher watcher = new PathWatcher(logList, fakeTime);
        LogStore store = new LogStoreImpl(alwaysCompliantStorePolicy, logList, metrics, watcher);
        assertEquals("The log should be loaded", LogStore.State.COMPLIANT, store.getState());

        Path oldParentDir = parentDir;
        parentDir = grandParentDir.resolve("more_current");
        Files.move(oldParentDir, parentDir);
        logList = parentDir.resolve("log_list.json");

        inotifyWaitState(store, LogStore.State.NOT_FOUND);
        assertEquals(
                "The log should have been refreshed", LogStore.State.NOT_FOUND, store.getState());
    }

    private Path writeLogList(String content) throws IOException {
        grandParentDir = Files.createTempDirectory("v1");
        parentDir = Files.createDirectory(grandParentDir.resolve("current"));
        Path file = Files.createFile(parentDir.resolve("log_list.json"));
        Files.write(file, content.getBytes());
        return file;
    }

    /* We are testing the real inotify interface from the system. There could
     * be some delay between the file being deleted and the notification to the
     * process. In practice, this is about 1~5ms. Iterate a few times (20ms at
     * most), to avoid any flakiness in the test.
     */
    private void inotifyWaitState(LogStore store, LogStore.State expectedState)
            throws InterruptedException {
        for (int i = 0; i < 10; i++) {
            if (store.getState() == expectedState) {
                break;
            }
            Thread.sleep(2);
        }
    }
}
