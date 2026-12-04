/*
 * Copyright © 2026 anyilanxin zxh (anyilanxin@aliyun.com)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.anyilanxin.kunpeng.cluster.utils.concurrent;

import java.util.function.IntConsumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 带看门狗的进程主动退出。
 *
 * <p>用于「组件自愈失败后继续半死运行比停机更糟」的场景（如 Aeron 传输重建失败）：调用 {@link #exit(int, String, long)} 先启动 daemon
 * 看门狗线程再 {@code System.exit}。 {@code System.exit} 顺序执行 shutdown hook（优雅清理、sink 冲刷等），某一步死等时由看门狗在
 * {@code haltAfterMs} 后 {@link Runtime#halt(int)} 强制终止——hook 链的有界兜底。
 *
 * <p>{@code halt} 直接杀 JVM 不再执行任何 hook；引擎已落盘数据（journal 追加即 force）不受影响，仅丢失 hook 侧的收尾动作。
 *
 * <p>退出动作与 halt 动作经构造注入，测试中以记录型桩替换验证时序（真实动作会终止测试 JVM）。
 *
 * @author zxuanhong
 * @since 2026.11.1
 */
public final class ProcessExitWatchdog {

  private static final Logger LOGGER = LoggerFactory.getLogger(ProcessExitWatchdog.class);

  /** 默认实例：真实执行 {@code System.exit} 与 {@code Runtime.halt}。 */
  public static final ProcessExitWatchdog DEFAULT =
      new ProcessExitWatchdog(System::exit, Runtime.getRuntime()::halt);

  private final IntConsumer exitAction;
  private final IntConsumer haltAction;

  /**
   * @param exitAction 主动退出动作（接收退出码），生产为 {@code System::exit}
   * @param haltAction 强制终止动作（接收退出码），生产为 {@code Runtime::halt}
   */
  public ProcessExitWatchdog(final IntConsumer exitAction, final IntConsumer haltAction) {
    this.exitAction = exitAction;
    this.haltAction = haltAction;
  }

  /**
   * 启动看门狗并主动退出进程。
   *
   * @param exitCode 退出码（各组件自定义，如 Aeron 传输为 157，与虚拟机错误的 156 区分）
   * @param reason 退出原因（记入日志，排障定位）
   * @param haltAfterMs shutdown hook 链卡死时看门狗强制终止的等待上限
   */
  public void exit(final int exitCode, final String reason, final long haltAfterMs) {
    final Thread watchdog =
        Thread.ofPlatform()
            .daemon()
            .name("process-exit-watchdog-" + exitCode)
            .unstarted(
                () -> {
                  try {
                    Thread.sleep(haltAfterMs);
                  } catch (final InterruptedException ignore) {
                    // 正常退出路径（虚拟机终止中）打断看门狗，无需处理
                  }
                  LOGGER.error(
                      "shutdown hook 链超时({}ms)未完成, 强制终止进程: exitCode={}", haltAfterMs, exitCode);
                  haltAction.accept(exitCode);
                });
    watchdog.start();
    LOGGER.error("进程主动退出: exitCode={}, reason={}", exitCode, reason);
    exitAction.accept(exitCode);
  }
}
