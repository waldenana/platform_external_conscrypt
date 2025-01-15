/* GENERATED SOURCE. DO NOT MODIFY. */
/*
 * Copyright 2025 The Android Open Source Project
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

import static java.nio.file.StandardWatchEventKinds.ENTRY_CREATE;
import static java.nio.file.StandardWatchEventKinds.ENTRY_DELETE;
import static java.nio.file.StandardWatchEventKinds.ENTRY_MODIFY;
import static java.nio.file.StandardWatchEventKinds.OVERFLOW;

import com.android.org.conscrypt.Internal;

import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * PathWatch for /data/misc/keychain/ct/v1/current/log_list.json
 *
 *  If the log list is accessible, a WatchService is setup to instantly detect
 *  removals (i.e., kill switch activation) or updates (i.e., new log list). If
 *  not accessible, an exponential backoff is setup to detect when the log list
 *  is available. It is not possible to only set up a WatchService as the root
 *  directory (/data/misc/keychain) is not readable.
 * @hide This class is not part of the Android public SDK API
 */
@Internal
public final class PathWatcher {
    enum State { UNINITIALIZED, WAITING_PARENT_DIR, WATCHING_FILE }

    static final long INIT_WAIT_DELAY_IN_MS = 2L * 60 * 1000; // 2 minutes.
    static final long MAX_WAIT_DELAY_IN_MS = 2L * 60 * 60 * 1000; // 2 hours.
    private static final Logger logger = Logger.getLogger(PathWatcher.class.getName());

    private Supplier<Long> clock;
    private Path path;
    private State state;
    private WatchService watcher;
    private long waitDelay;
    private long waitStart;

    /* We do not have access to InstantSource. Implement a similar pattern using Supplier. */
    static class SystemTimeSupplier implements Supplier<Long> {
        @Override
        public Long get() {
            return System.currentTimeMillis();
        }
    }

    public PathWatcher(Path path) {
        this(path, new SystemTimeSupplier());
    }

    public PathWatcher(Path path, Supplier<Long> clock) {
        try {
            watcher = FileSystems.getDefault().newWatchService();
        } catch (Exception e) {
            logger.log(Level.WARNING, "Unable to create a new WatchService", e);
        }
        state = State.UNINITIALIZED;
        this.path = path;
        this.clock = clock;
    }

    private boolean setupWatch() {
        if (watcher == null) {
            return false;
        }
        // The log list is stored at:
        // /data/misc/keychain/ct/v1/current/log_list.json. When the log list
        // is updated, an atomic change of the "current" symlink occurs. We
        // watch the grand-parent directory to detect that change.
        Path parent = path.getParent();
        if (parent == null) {
            throw new IllegalArgumentException("Unable to get the parent of " + path);
        }
        Path grandParent = parent.getParent();
        if (grandParent == null) {
            throw new IllegalArgumentException("Unable to get the grand-parent of " + path);
        }
        try {
            parent.register(watcher, ENTRY_CREATE, ENTRY_MODIFY, ENTRY_DELETE);
            grandParent.register(watcher, ENTRY_CREATE, ENTRY_MODIFY, ENTRY_DELETE);
        } catch (Exception e) {
            // The registration will fail if the directories do not exist yet.
            return false;
        }
        return true;
    }

    /**
     * Indicates if the watched file may have been updated
     *
     * The return value is only an indicatation that the file may have been
     * created/updated/removed. By design, the file status may change between
     * calling this method and any ulterior access to the file.
     */
    public boolean hasBeenUpdated() {
        synchronized (this) {
            if (state == State.UNINITIALIZED) {
                if (setupWatch()) {
                    state = State.WATCHING_FILE;
                } else {
                    state = State.WAITING_PARENT_DIR;
                    waitStart = clock.get();
                    waitDelay = INIT_WAIT_DELAY_IN_MS;
                }
                return false;
            } else if (state == State.WATCHING_FILE) {
                WatchKey key = watcher.poll();
                if (key == null) {
                    // No update available.
                    return false;
                }
                // WatchKey requires that reset() is called to flush the already
                // processed events. Make sure reset() is always called by using a
                // variable for the return value.
                boolean ret = false;
                if (!key.isValid()) {
                    // If the key is not valid anymore, the directory has been
                    // deleted. Fall back to time-based checks.
                    state = State.WAITING_PARENT_DIR;
                    waitStart = clock.get();
                    waitDelay = INIT_WAIT_DELAY_IN_MS;
                    ret = true;
                } else {
                    for (WatchEvent<?> event : key.pollEvents()) {
                        WatchEvent.Kind<?> kind = event.kind();
                        if (kind == OVERFLOW) {
                            continue;
                        }
                        // If this is not an OVERFLOW, the file has been
                        // created or modified. Either way, return true.
                        ret = true;
                    }
                }
                boolean valid = key.reset();
                if (!valid) {
                    state = State.WAITING_PARENT_DIR;
                    waitStart = clock.get();
                    waitDelay = INIT_WAIT_DELAY_IN_MS;
                    ret = true;
                }
                return ret;
            } else if (state == State.WAITING_PARENT_DIR) {
                long now = clock.get();
                if (waitStart + waitDelay > now) {
                    // We haven't waited enough.
                    return false;
                }
                if (!Files.isReadable(path)) {
                    // The file still doesn't exist. Let's increase the delay.
                    waitDelay = Math.max(waitDelay * 2, MAX_WAIT_DELAY_IN_MS);
                    return false;
                }
                // The log list has been found. Start watching it.
                if (setupWatch()) {
                    state = State.WATCHING_FILE;
                    return true;
                } else {
                    // The file disappeared shortly after being created. This
                    // is likely a transient issue. Keep the current state.
                    return false;
                }
            }
            return false;
        }
    }
}
