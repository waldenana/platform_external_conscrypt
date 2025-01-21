/*
 * Copyright (C) 2024 The Android Open Source Project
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

package org.conscrypt;

import javax.net.ssl.TrustManager;

/**
 * @hide This class is not part of the Android public SDK API
 */
@Internal
public class Spake2PlusTrustManager implements TrustManager {
<<<<<<< HEAD   (9af440 [automerger skipped] Update certificate used for testing bla)

  Spake2PlusTrustManager() {}

  public void checkClientTrusted() {}

  public void checkServerTrusted() {}
||||||| BASE
=======
    Spake2PlusTrustManager() {}

    public void checkClientTrusted() {}

    public void checkServerTrusted() {}
>>>>>>> BRANCH (63ac9c Rename registration_record to L for SPAKE2+ parameters (#129)
}