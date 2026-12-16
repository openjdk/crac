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
import jdk.test.lib.crac.CracTest;
import jdk.test.lib.crac.CracEngine;
import jdk.test.lib.crac.CracTestArg;
import jdk.test.lib.Utils;
import jdk.test.lib.Asserts;
import java.nio.file.Path;
import java.nio.file.Files;

/**
 * @test
 * @bug 8398441
 * @summary After restore the log file starts empty, with filecount > 0 the
 *          previous file is archived, with filecount=0 it is truncated.
 * @library /test/lib
 * @build LoggingFileArchiveSimulTest
 * @run driver jdk.test.lib.crac.CracTest 5
 * @run driver jdk.test.lib.crac.CracTest 0
 */
public class LoggingFileArchiveSimulTest implements CracTest {
    private static final String POST_RESTORE_DONE = "Restore Done";
    private static final String LOG_REOPEN_FAILED = "Could not reopen log file";
    private static final String ARCHIVE_FILE_NAME = "gc.log.0";
    private static final String GC_INIT_MARKER = "Version: ";
    private static final String GC_REASON = "System.gc()";
    private static final String LOG_FILE_NAME = "gc.log";

    @CracTestArg(value = 0)
    int fileCount;

    @CracTestArg(value = 1, optional = true)
    String logDir;

    @Override
    public void test() throws Exception {
        Path dir = Utils.createTempDirectory("archive-on-restore");
        Path log = dir.resolve(LOG_FILE_NAME);
        new CracBuilder()
                .engine(CracEngine.SIMULATE)
                .args(CracTest.args(dir.toString()))
                .vmOption("-Xlog:gc*=info:file=" + log + "::filecount=" + fileCount)
                .doCheckpointToAnalyze()
                .shouldHaveExitValue(0)
                .shouldNotContain(LOG_REOPEN_FAILED)
                .shouldContain(POST_RESTORE_DONE);
    }

    @Override
    public void exec() throws Exception {
        Path dir = Path.of(logDir);
        Path gcLog = dir.resolve(LOG_FILE_NAME);
        Path archived = dir.resolve(ARCHIVE_FILE_NAME);
        String pre = Files.readString(gcLog);
        Asserts.assertTrue(pre.contains(GC_INIT_MARKER), "no pre-checkpoint GC output in " + gcLog);
        Asserts.assertTrue(Files.notExists(archived), "unexpected " + archived + " before checkpoint");
        CRaCMXBean.getCRaCMXBean().checkpointRestore();
        System.gc();
        Asserts.assertTrue(Files.isRegularFile(gcLog), "expected " + gcLog + " after restore");
        String post = Files.readString(gcLog);
        Asserts.assertFalse(post.contains(GC_INIT_MARKER), "new " + gcLog + " is not fresh");
        Asserts.assertTrue(post.contains(GC_REASON), "no post-restore GC output in " + gcLog);
        if (fileCount > 0) {
            Asserts.assertTrue(Files.isRegularFile(archived), "expected " + archived + " after restore");
            Asserts.assertTrue(Files.readString(archived).startsWith(pre), archived + " does not start with pre-checkpoint content");
        } else {
            Asserts.assertTrue(Files.notExists(archived), "unexpected " + archived + " with filecount=0");
        }
        System.out.println(POST_RESTORE_DONE);
    }
}
