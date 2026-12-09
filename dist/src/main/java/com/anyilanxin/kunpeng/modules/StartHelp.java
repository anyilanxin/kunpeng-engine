/*
 * Copyright © 2026 anyilanxin zxh(anyilanxin@aliyun.com)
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
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package com.anyilanxin.kunpeng.modules;

import com.anyilanxin.kunpeng.modules.broker.BrokerModuleConfiguration;
import com.anyilanxin.kunpeng.modules.broker.health.BrokerHealthConfigurationInitializer;
import com.anyilanxin.kunpeng.modules.gateway.GatewayModuleConfiguration;
import com.anyilanxin.kunpeng.modules.gateway.health.GatewayHealthConfigurationInitializer;
import com.anyilanxin.kunpeng.utils.error.FatalErrorHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.SimpleCommandLinePropertySource;
import org.springframework.core.env.StandardEnvironment;

/**
 * start help
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class StartHelp {
  public static final Logger LOGGER = LoggerFactory.getLogger("com.anyilanxin.kunpeng");
  private final SpringApplication application;
  private final String[] args;

  private StartHelp(final SpringApplication application, final String[] args) {
    this.application = application;
    this.args = args;
  }

  public static StartHelp builder(final String[] args) {
    final StartType startType = bindArgs(args, "start.type", StartType.class, StartType.BROKER);
    setDefaultGlobalConfiguration(args, startType);
    final SpringApplication application;
    if (startType == StartType.GATEWAY) {
      application = gateway(args);
    } else {
      application = broker(args);
    }
    return new StartHelp(application, args);
  }

  /** start（启动参数原样传给 SpringApplication，CLI 传入的 -- 参数不丢失） */
  public void run() {
    application.run(args);
  }

  /**
   * 解析 broker 进程的内嵌网关开关，命令行参数 &gt; 系统属性 &gt; 环境变量；独立 gateway 形态与此开关无关。
   *
   * <p>支持 --kunpeng.broker.gateway.enable=false、-Dkunpeng.broker.gateway.enable=false、环境变量
   * KUNPENG_BROKER_GATEWAY_ENABLE=false
   */
  private static boolean enableGateway(final String[] args) {
    return bindArgs(args, "kunpeng.broker.gateway.enable", Boolean.class, true);
  }

  /** 仅broker */
  private static SpringApplication broker(final String[] args) {
    return createDefaultApplicationBuilder()
        .sources(BrokerModuleConfiguration.class)
        .profiles(ProfileType.BROKER.getId(), ProfileType.STANDALONE.getId())
        .initializers(new BrokerHealthConfigurationInitializer())
        .build(args);
  }

  /** 仅gateway */
  private static SpringApplication gateway(final String[] args) {
    return createDefaultApplicationBuilder()
        .sources(GatewayModuleConfiguration.class)
        .profiles(ProfileType.GATEWAY.getId(), ProfileType.STANDALONE.getId())
        .initializers(new GatewayHealthConfigurationInitializer())
        .build(args);
  }

  /**
   * 设置默认全局配置：未捕获异常兜底与 grpc allocator 对所有进程形态生效（内嵌网关的 broker 同样跑 grpc
   * server，缺兜底会退化为崩溃线程死掉、进程半死）；日志/应用名与 banner 按形态区分——内嵌形态承载两面服务用统一主名， 分离形态用类型后缀。
   */
  private static void setDefaultGlobalConfiguration(
      final String[] args, final StartType startType) {
    Thread.setDefaultUncaughtExceptionHandler(FatalErrorHandler.uncaughtExceptionHandler(LOGGER));
    putSystemPropertyIfAbsent("io.grpc.netty.useCustomAllocator", Boolean.toString(false));
    // enableGateway 仅在 broker 形态求值（短路），独立 gateway 不看 broker 内嵌开关
    final boolean embeddedGateway = startType == StartType.BROKER && enableGateway(args);
    final String processName = embeddedGateway ? "kunpeng" : "kunpeng-" + startType.getId();
    final String bannerName = embeddedGateway ? "kunpeng" : startType.getId();
    putSystemPropertyIfAbsent("logging.file.name", processName);
    putSystemPropertyIfAbsent("application.name", processName);
    putSystemPropertyIfAbsent(
        "spring.banner.location", "classpath:/banners/" + bannerName + ".txt");
  }

  /** 按命令行参数 &gt; 系统属性 &gt; 环境变量的优先级从启动参数绑定配置值，绑定失败取默认值。 */
  private static <T> T bindArgs(
      final String[] args, final String key, final Class<T> type, final T defaultValue) {
    final StandardEnvironment environment = new StandardEnvironment();
    environment.getPropertySources().addFirst(new SimpleCommandLinePropertySource(args));
    return Binder.get(environment).bind(key, Bindable.of(type)).orElse(defaultValue);
  }

  /** 创建默认应用程序构建器 */
  private static SpringApplicationBuilder createDefaultApplicationBuilder() {
    return new SpringApplicationBuilder().web(WebApplicationType.REACTIVE).logStartupInfo(true);
  }

  /** 设置系统参数 */
  private static void putSystemPropertyIfAbsent(final String key, final String value) {
    if (System.getProperty(key) == null) {
      System.setProperty(key, value);
    }
  }
}
