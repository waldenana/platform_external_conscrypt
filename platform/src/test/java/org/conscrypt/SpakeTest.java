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

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.runner.RunWith;
import org.junit.rules.TestRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runners.JUnit4;

import android.net.ssl.PakeClientKeyManagerParameters;
import android.net.ssl.PakeServerKeyManagerParameters;
import android.net.ssl.PakeOption;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.security.KeyManagementException;
import java.util.Arrays;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import javax.net.SocketFactory;
import javax.net.ssl.KeyManager;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.ManagerFactoryParameters;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLHandshakeException;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;

import org.conscrypt.Spake2PlusKeyManager;


@RunWith(JUnit4.class)
public class SpakeTest {
    private static final byte[] CLIENT_ID = new byte[] {4, 5, 6};
    private static final byte[] SERVER_ID = new byte[] {7, 8, 9};
    private final ThreadGroup threadGroup = new ThreadGroup("SpakeTest");
    private final ExecutorService executor =
        Executors.newCachedThreadPool(t -> new Thread(threadGroup, t));

    @Test
    public void testSpake2PlusPassword() throws Exception {
        InetAddress hostC = TestUtils.getLoopbackAddress();
        InetAddress hostS = TestUtils.getLoopbackAddress();

        byte[] password = new byte[] {1, 2, 3};

        PakeOption option = new PakeOption.Builder("SPAKE2PLUS_PRERELEASE")
                                    .addMessageComponent("password", password)
                                    .build();

        TrustManagerFactory tmf = TrustManagerFactory.getInstance("PAKE");
        tmf.init((ManagerFactoryParameters) null);

        PakeClientKeyManagerParameters kmfParamsClient = new PakeClientKeyManagerParameters
            .Builder()
            .setClientId(CLIENT_ID.clone())
            .setServerId(SERVER_ID.clone())
            .addOption(option)
            .build();

        KeyManagerFactory kmfClient = KeyManagerFactory.getInstance("PAKE");
        kmfClient.init(kmfParamsClient);
        KeyManager[] keyManagersClient = kmfClient.getKeyManagers();
        assertTrue(keyManagersClient.length == 1);
        assertTrue(keyManagersClient[0] instanceof Spake2PlusKeyManager);
        Spake2PlusKeyManager spake2PlusKeyManagerClient = (Spake2PlusKeyManager) keyManagersClient[0];
        assertTrue(spake2PlusKeyManagerClient.isClient());

        SSLContext contextClient = SSLContext.getInstance("TlsV1.3");
        contextClient.init(keyManagersClient, tmf.getTrustManagers(), null);

        PakeServerKeyManagerParameters kmfParamsServer = new PakeServerKeyManagerParameters
            .Builder()
            .setOptions(CLIENT_ID.clone(), SERVER_ID.clone(), Arrays.asList(option))
            .build();

        KeyManagerFactory kmfServer = KeyManagerFactory.getInstance("PAKE");
        kmfServer.init(kmfParamsServer);
        KeyManager[] keyManagersServer = kmfServer.getKeyManagers();
        assertTrue(keyManagersServer.length == 1);
        assertTrue(keyManagersServer[0] instanceof Spake2PlusKeyManager);
        Spake2PlusKeyManager spakeKeyManagerServer = (Spake2PlusKeyManager) keyManagersServer[0];
        assertFalse(spakeKeyManagerServer.isClient());

        SSLContext contextServer = SSLContext.getInstance("TlsV1.3");
        contextServer.init(keyManagersServer, tmf.getTrustManagers(), null);

        SSLServerSocket serverSocket =
                (SSLServerSocket) contextServer.getServerSocketFactory().createServerSocket();
        serverSocket.bind(new InetSocketAddress(hostS, 0));
        SSLSocket client =
                (SSLSocket)
                        contextClient
                                .getSocketFactory()
                                .createSocket(hostC, serverSocket.getLocalPort());
        SSLSocket server = (SSLSocket) serverSocket.accept();

        assertTrue(client.getUseClientMode());
        Future<Void> s = runAsync(() -> {
            server.startHandshake();
            return null;
        });
        try {
            client.startHandshake();
            s.get();
            fail();
        } catch (SSLHandshakeException e) {
            // Expected
        }
        server.close();
        client.close();
    }

    // Test vector 1 from https://www.rfc-editor.org/rfc/rfc9383
    private static final byte[] ID_PROVER = new byte[] {0x63, 0x6c, 0x69, 0x65,
      0x6e, 0x74}; // "client"
    private static final byte[] ID_VERIFIER = new byte[] {0x73, 0x65, 0x72,
      0x76, 0x65, 0x72}; // "server"
    private static final byte[] W_0 = new byte[] {0xbb, 0x8e, 0x1b, 0xbc, 0xf3,
      0xc4, 0x8f, 0x62, 0xc0, 0x8d, 0xb2, 0x43, 0x65, 0x2a, 0xe5, 0x5d,
      0x3e, 0x55, 0x86, 0x05, 0x3f, 0xca, 0x77, 0x10, 0x29, 0x94, 0xf2,
      0x3a, 0xd9, 0x54, 0x91, 0xb3};
    private static final byte[] W_1 = new byte[] {0x7e, 0x94, 0x5f, 0x34, 0xd7,
      0x87, 0x85, 0xb8, 0xa3, 0xef, 0x44, 0xd0, 0xdf, 0x5a, 0x1a, 0x97,
      0xd6, 0xb3, 0xb4, 0x60, 0x40, 0x9a, 0x34, 0x5c, 0xa7, 0x83, 0x03,
      0x87, 0xa7, 0x4b, 0x1d, 0xba};
    private static final byte[] L = new byte[] {0x04, 0xeb, 0x7c, 0x9d, 0xb3,
      0xd9, 0xa9, 0xeb, 0x1f, 0x8a, 0xda, 0xb8, 0x1b, 0x57, 0x94, 0xc1,
      0xf1, 0x3a, 0xe3, 0xe2, 0x25, 0xef, 0xbe, 0x91, 0xea, 0x48, 0x74,
      0x25, 0x85, 0x4c, 0x7f, 0xc0, 0x0f, 0x00, 0xbf, 0xed, 0xcb, 0xd0,
      0x9b, 0x24, 0x00, 0x14, 0x2d, 0x40, 0xa1, 0x4f, 0x20, 0x64, 0xef,
      0x31, 0xdf, 0xaa, 0x90, 0x3b, 0x91, 0xd1, 0xfa, 0xea, 0x70, 0x93,
      0xd8, 0x35, 0x96, 0x6e, 0xfd};

    @Test
    public void testSpake2PlusFields() throws Exception {
        InetAddress hostC = TestUtils.getLoopbackAddress();
        InetAddress hostS = TestUtils.getLoopbackAddress();

        byte[] password = new byte[] {1, 2, 3};

        PakeOption optionClient = new PakeOption.Builder("SPAKE2PLUS_PRERELEASE")
                                    .addMessageComponent("w0", W_0.clone())
                                    .addMessageComponent("w1", W_1.clone())
                                    .build();
        PakeOption optionServer = new PakeOption.Builder("SPAKE2PLUS_PRERELEASE")
                                    .addMessageComponent("w0", W_0.clone())
                                    .addMessageComponent("L", L.clone())
                                    .build();

        TrustManagerFactory tmf = TrustManagerFactory.getInstance("PAKE");
        tmf.init((ManagerFactoryParameters) null);

        PakeClientKeyManagerParameters kmfParamsClient = new PakeClientKeyManagerParameters
            .Builder()
            .setClientId(ID_PROVER.clone())
            .setServerId(ID_VERIFIER.clone())
            .addOption(optionClient)
            .build();

        KeyManagerFactory kmfClient = KeyManagerFactory.getInstance("PAKE");
        kmfClient.init(kmfParamsClient);
        KeyManager[] keyManagersClient = kmfClient.getKeyManagers();
        assertTrue(keyManagersClient.length == 1);
        assertTrue(keyManagersClient[0] instanceof Spake2PlusKeyManager);
        Spake2PlusKeyManager spake2PlusKeyManagerClient = (Spake2PlusKeyManager) keyManagersClient[0];
        assertTrue(spake2PlusKeyManagerClient.isClient());

        SSLContext contextClient = SSLContext.getInstance("TlsV1.3");
        contextClient.init(keyManagersClient, tmf.getTrustManagers(), null);

        PakeServerKeyManagerParameters kmfParamsServer = new PakeServerKeyManagerParameters
            .Builder()
            .setOptions(ID_PROVER.clone(), ID_VERIFIER.clone(), Arrays.asList(optionServer))
            .build();

        KeyManagerFactory kmfServer = KeyManagerFactory.getInstance("PAKE");
        kmfServer.init(kmfParamsServer);
        KeyManager[] keyManagersServer = kmfServer.getKeyManagers();
        assertTrue(keyManagersServer.length == 1);
        assertTrue(keyManagersServer[0] instanceof Spake2PlusKeyManager);
        Spake2PlusKeyManager spakeKeyManagerServer = (Spake2PlusKeyManager) keyManagersServer[0];
        assertFalse(spakeKeyManagerServer.isClient());

        SSLContext contextServer = SSLContext.getInstance("TlsV1.3");
        contextServer.init(keyManagersServer, tmf.getTrustManagers(), null);

        SSLServerSocket serverSocket =
                (SSLServerSocket) contextServer.getServerSocketFactory().createServerSocket();
        serverSocket.bind(new InetSocketAddress(hostS, 0));
        SSLSocket client =
                (SSLSocket)
                        contextClient
                                .getSocketFactory()
                                .createSocket(hostC, serverSocket.getLocalPort());
        SSLSocket server = (SSLSocket) serverSocket.accept();

        assertTrue(client.getUseClientMode());
        Future<Void> s = runAsync(() -> {
            server.startHandshake();
            return null;
        });
        try {
            client.startHandshake();
            s.get();
            fail();
        } catch (SSLHandshakeException e) {
            // Expected
        }
        server.close();
        client.close();
    }

    @Test
    public void testSpake2PlusFieldsInvalidIds() throws Exception {
        InetAddress hostC = TestUtils.getLoopbackAddress();
        InetAddress hostS = TestUtils.getLoopbackAddress();

        byte[] password = new byte[] {1, 2, 3};

        PakeOption optionClient = new PakeOption.Builder("SPAKE2PLUS_PRERELEASE")
                                    .addMessageComponent("w0", W_1.clone())
                                    .addMessageComponent("w1", W_1.clone())
                                    .build();
        PakeOption optionServer = new PakeOption.Builder("SPAKE2PLUS_PRERELEASE")
                                    .addMessageComponent("w0", W_1.clone())
                                    .addMessageComponent("L", L.clone())
                                    .build();

        TrustManagerFactory tmf = TrustManagerFactory.getInstance("PAKE");
        tmf.init((ManagerFactoryParameters) null);

        PakeClientKeyManagerParameters kmfParamsClient = new PakeClientKeyManagerParameters
            .Builder()
            .setClientId(CLIENT_ID.clone())
            .setServerId(ID_VERIFIER.clone())
            .addOption(optionClient)
            .build();

        KeyManagerFactory kmfClient = KeyManagerFactory.getInstance("PAKE");
        kmfClient.init(kmfParamsClient);
        KeyManager[] keyManagersClient = kmfClient.getKeyManagers();
        assertTrue(keyManagersClient.length == 1);
        assertTrue(keyManagersClient[0] instanceof Spake2PlusKeyManager);
        Spake2PlusKeyManager spake2PlusKeyManagerClient = (Spake2PlusKeyManager) keyManagersClient[0];
        assertTrue(spake2PlusKeyManagerClient.isClient());

        SSLContext contextClient = SSLContext.getInstance("TlsV1.3");
        contextClient.init(keyManagersClient, tmf.getTrustManagers(), null);

        PakeServerKeyManagerParameters kmfParamsServer = new PakeServerKeyManagerParameters
            .Builder()
            .setOptions(CLIENT_ID.clone(), ID_VERIFIER.clone(), Arrays.asList(optionServer))
            .build();

        KeyManagerFactory kmfServer = KeyManagerFactory.getInstance("PAKE");
        kmfServer.init(kmfParamsServer);
        KeyManager[] keyManagersServer = kmfServer.getKeyManagers();
        assertTrue(keyManagersServer.length == 1);
        assertTrue(keyManagersServer[0] instanceof Spake2PlusKeyManager);
        Spake2PlusKeyManager spakeKeyManagerServer = (Spake2PlusKeyManager) keyManagersServer[0];
        assertFalse(spakeKeyManagerServer.isClient());

        SSLContext contextServer = SSLContext.getInstance("TlsV1.3");
        contextServer.init(keyManagersServer, tmf.getTrustManagers(), null);

        SSLServerSocket serverSocket =
                (SSLServerSocket) contextServer.getServerSocketFactory().createServerSocket();
        serverSocket.bind(new InetSocketAddress(hostS, 0));
        SSLSocket client =
                (SSLSocket)
                        contextClient
                                .getSocketFactory()
                                .createSocket(hostC, serverSocket.getLocalPort());
        SSLSocket server = (SSLSocket) serverSocket.accept();

        assertTrue(client.getUseClientMode());
        Future<Void> s = runAsync(() -> {
            server.startHandshake();
            return null;
        });
        try {
            client.startHandshake();
            s.get();
            fail();
        } catch (SSLHandshakeException e) {
            // Expected
        }
        server.close();
        client.close();
    }

    @Test
    public void testSpake2PlusFieldsInvalidFields() throws Exception {
        InetAddress hostC = TestUtils.getLoopbackAddress();
        InetAddress hostS = TestUtils.getLoopbackAddress();

        byte[] password = new byte[] {1, 2, 3};

        PakeOption optionClient = new PakeOption.Builder("SPAKE2PLUS_PRERELEASE")
                                    .addMessageComponent("w0", W_1.clone())
                                    .addMessageComponent("w1", W_1.clone())
                                    .build();
        PakeOption optionServer = new PakeOption.Builder("SPAKE2PLUS_PRERELEASE")
                                    .addMessageComponent("w0", W_1.clone())
                                    .addMessageComponent("L", L.clone())
                                    .build();

        TrustManagerFactory tmf = TrustManagerFactory.getInstance("PAKE");
        tmf.init((ManagerFactoryParameters) null);

        PakeClientKeyManagerParameters kmfParamsClient = new PakeClientKeyManagerParameters
            .Builder()
            .setClientId(ID_PROVER.clone())
            .setServerId(ID_VERIFIER.clone())
            .addOption(optionClient)
            .build();

        KeyManagerFactory kmfClient = KeyManagerFactory.getInstance("PAKE");
        kmfClient.init(kmfParamsClient);
        KeyManager[] keyManagersClient = kmfClient.getKeyManagers();
        assertTrue(keyManagersClient.length == 1);
        assertTrue(keyManagersClient[0] instanceof Spake2PlusKeyManager);
        Spake2PlusKeyManager spake2PlusKeyManagerClient = (Spake2PlusKeyManager) keyManagersClient[0];
        assertTrue(spake2PlusKeyManagerClient.isClient());

        SSLContext contextClient = SSLContext.getInstance("TlsV1.3");
        contextClient.init(keyManagersClient, tmf.getTrustManagers(), null);

        PakeServerKeyManagerParameters kmfParamsServer = new PakeServerKeyManagerParameters
            .Builder()
            .setOptions(ID_PROVER.clone(), ID_VERIFIER.clone(), Arrays.asList(optionServer))
            .build();

        KeyManagerFactory kmfServer = KeyManagerFactory.getInstance("PAKE");
        kmfServer.init(kmfParamsServer);
        KeyManager[] keyManagersServer = kmfServer.getKeyManagers();
        assertTrue(keyManagersServer.length == 1);
        assertTrue(keyManagersServer[0] instanceof Spake2PlusKeyManager);
        Spake2PlusKeyManager spakeKeyManagerServer = (Spake2PlusKeyManager) keyManagersServer[0];
        assertFalse(spakeKeyManagerServer.isClient());

        SSLContext contextServer = SSLContext.getInstance("TlsV1.3");
        contextServer.init(keyManagersServer, tmf.getTrustManagers(), null);

        SSLServerSocket serverSocket =
                (SSLServerSocket) contextServer.getServerSocketFactory().createServerSocket();
        serverSocket.bind(new InetSocketAddress(hostS, 0));
        SSLSocket client =
                (SSLSocket)
                        contextClient
                                .getSocketFactory()
                                .createSocket(hostC, serverSocket.getLocalPort());
        SSLSocket server = (SSLSocket) serverSocket.accept();

        assertTrue(client.getUseClientMode());
        Future<Void> s = runAsync(() -> {
            server.startHandshake();
            return null;
        });
        try {
            client.startHandshake();
            s.get();
            fail();
        } catch (SSLHandshakeException e) {
            // Expected
        }
        server.close();
        client.close();
    }

    @Test
    public void testSpake2PlusAndOthersInvalid() throws Exception {
        byte[] password = new byte[] {1, 2, 3};

        PakeOption option = new PakeOption.Builder("SPAKE2PLUS_PRERELEASE")
                                    .addMessageComponent("password", password)
                                    .build();

        PakeClientKeyManagerParameters pakeParams = new PakeClientKeyManagerParameters
            .Builder()
            .setClientId(CLIENT_ID.clone())
            .setServerId(SERVER_ID.clone())
            .addOption(option)
            .build();

        KeyManagerFactory kmf = KeyManagerFactory.getInstance("PAKE");
        kmf.init(pakeParams);

        KeyManager[] keyManagers = kmf.getKeyManagers();

        KeyManagerFactory kmf2 =
                KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        kmf2.init(null, null);

        // Add a x509 key manager to the array.
        KeyManager[] keyManagersWithx509 = Arrays.copyOf(keyManagers, keyManagers.length + 1);

        keyManagersWithx509[keyManagers.length] = kmf2.getKeyManagers()[0];

        TrustManagerFactory tmf = TrustManagerFactory.getInstance("PAKE");
        tmf.init((ManagerFactoryParameters) null);
        TrustManager[] trustManagers = tmf.getTrustManagers();

        SSLContext sslContext = SSLContext.getInstance("TlsV1.3");
        // Should throw due to both SPAKE and x509 key managers
        assertThrows(
                KeyManagementException.class,
                () ->
                        sslContext.init(
                                keyManagersWithx509,
                                trustManagers,
                                null));
    }


    @Test
    public void testSpake2PlusNoTrustOrKeyInvalid() throws Exception {
        byte[] password = new byte[] {1, 2, 3};

        PakeOption option = new PakeOption.Builder("SPAKE2PLUS_PRERELEASE")
                                    .addMessageComponent("password", password)
                                    .build();

        PakeClientKeyManagerParameters pakeParams = new PakeClientKeyManagerParameters
            .Builder()
            .setClientId(CLIENT_ID.clone())
            .setServerId(SERVER_ID.clone())
            .addOption(option)
            .build();

        KeyManagerFactory kmf = KeyManagerFactory.getInstance("PAKE");
        kmf.init(pakeParams);

        KeyManager[] keyManagers = kmf.getKeyManagers();

        TrustManagerFactory tmf = TrustManagerFactory.getInstance("PAKE");
        tmf.init((ManagerFactoryParameters) null);
        TrustManager[] trustManagers = tmf.getTrustManagers();

        SSLContext sslContext = SSLContext.getInstance("TlsV1.3");
        assertThrows(
                KeyManagementException.class,
                () ->
                        sslContext.init(
                                keyManagers,
                                null,
                                null));

        assertThrows(
                KeyManagementException.class,
                () ->
                        sslContext.init(
                                null,
                                trustManagers,
                                null));
    }

    private <T> Future<T> runAsync(Callable<T> callable) {
        return executor.submit(callable);
    }
}