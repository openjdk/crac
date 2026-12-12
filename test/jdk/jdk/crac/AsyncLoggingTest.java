/*
 * Copyright (c) 2026, Azul Systems, Inc. All rights reserved.
 * DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
 *
 * This code is free software; you can redistribute it and/or modify it
 * under the terms of the GNU General Public License version 2 only, as
 * published by the Free Software Foundation.
 *
 * This code is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
 * FITNESS FOR A PARTICULAR PURPOSE.  See the GNU General Public License
 * version 2 for more details (a copy is included in the LICENSE file that
 * accompanied this code).
 *
 * You should have received a copy of the GNU General Public License version
 * 2 along with this work; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin St, Fifth Floor, Boston, MA 02110-1301 USA.
 *
 * Please contact Oracle, 500 Oracle Parkway, Redwood Shores, CA 94065 USA
 * or visit www.oracle.com if you need additional information or have any
 * questions.
 */

import jdk.crac.management.CRaCMXBean;
import jdk.test.lib.crac.CracBuilder;
import jdk.test.lib.crac.CracEngine;
import jdk.test.lib.crac.CracTest;
import jdk.test.lib.crac.CracTestArg;
import jdk.test.lib.dcmd.JMXExecutor;

/**
 * @test id=basic
 * @bug 8399070
 * @summary Checks that async logging doesn't hang with crac.
 * @library /test/lib
 * @build AsyncLoggingTest
 * @run driver jdk.test.lib.crac.CracTest drop false false
 * @run driver jdk.test.lib.crac.CracTest stall false false
 */
/**
 * @test id=vmlog
 * @bug 8399070
 * @summary Checks that async logging doesn't hang with crac
 *          when JMX tries to reconfigure stdout during checkpoint.
 * @library /test/lib
 * @build AsyncLoggingTest
 * @run driver jdk.test.lib.crac.CracTest drop true false
 * @run driver jdk.test.lib.crac.CracTest stall true false
 */
/**
 * @test id=tinybuffer
 * @bug 8399070
 * @summary Checks that stall mode in async logging doesn't
 *          hang with crac when buffer is full during checkpoint.
 * @library /test/lib
 * @build AsyncLoggingTest
 * @requires vm.debug
 * @run driver jdk.test.lib.crac.CracTest stall false true
 */
public class AsyncLoggingTest implements CracTest {
    private static volatile boolean shouldStop = false;
    private static final int NUM_CHECKPOINTS = 3;

    @CracTestArg(0)
    String asyncMode;

    @CracTestArg(1)
    boolean spawnJMX;

    @CracTestArg(2)
    boolean tinyBuffer;

    private void spawnJMXWorker() throws Exception {
        JMXExecutor executor = new JMXExecutor();
        Thread workerThread = new Thread(() -> {
            while (!shouldStop) {
                executor.execute("VM.log output=stdout what=gc=info");
            }
        });
        workerThread.setDaemon(true);
        workerThread.start();
        Thread.sleep(100);
    }

    @Override
    public void test() throws Exception {
        CracBuilder builder = new CracBuilder()
                .engine(CracEngine.SIMULATE)
                .vmOption("-Xlog:async:" + asyncMode);
        if (tinyBuffer) {
            builder.vmOption("-Xlog:gc*=info:file=gc.log")
                    .vmOption("-Xlog:crac=info")
                    .vmOption("-XX:AsyncLogBufferSize=192");
        }
        builder.doCheckpointToAnalyze()
                .shouldHaveExitValue(0)
                .shouldContain(RESTORED_MESSAGE);
    }

    @Override
    public void exec() throws Exception {
        if (spawnJMX) {
            spawnJMXWorker();
        }
        final var mxBean = CRaCMXBean.getCRaCMXBean();
        for (int i = 0; i < NUM_CHECKPOINTS; i++) {
            mxBean.checkpointRestore();
        }
        shouldStop = true;
        System.out.println(RESTORED_MESSAGE);
    }
}
