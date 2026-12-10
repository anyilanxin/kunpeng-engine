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
package com.anyilanxin.kunpeng.repository.business;

import static com.anyilanxin.kunpeng.kvstore.PredefinedColumnFamily.*;

import com.anyilanxin.kunpeng.kvstore.ColumnFamilies;
import com.anyilanxin.kunpeng.kvstore.PredefinedColumnFamily;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 数据列族
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public enum BusinessRepositoryColumnFamilies implements ColumnFamilies {
  // 本地数据,集群变更不进行数据迁移(仅在本分区存在)
  DEFAULT(DEFAULT_COLUMN_FAMILY, 0),
  DISTRIBUTE_PARALLEL(DEFAULT_COLUMN_FAMILY, 1),
  DISTRIBUTE_PARALLEL_INDEX(DEFAULT_COLUMN_FAMILY, 2),
  BUSINESS_VALUE_ROUTE(DEFAULT_COLUMN_FAMILY, 3),
  BUSINESS_VALUE_ROUTE_MESSAGE_CORRELATION(DEFAULT_COLUMN_FAMILY, 4),
  BUSINESS_VALUE_ROUTE_SIGN_CORRELATION(DEFAULT_COLUMN_FAMILY, 5),
  BUSINESS_VALUE_ROUTE_LOCK(DEFAULT_COLUMN_FAMILY, 6),
  SINK(DEFAULT_COLUMN_FAMILY, 7),
  PARTITION_STATE(DEFAULT_COLUMN_FAMILY, 8),

  // 全局数据，引导新分区时迁移(全局分区存在)
  RESOURCE_DEFINITION(GLOBAL_COLUMN_FAMILY, 40),
  DEPLOYMENT(GLOBAL_COLUMN_FAMILY, 41),
  PROCESS_DEFINITION(GLOBAL_COLUMN_FAMILY, 42),
  PROCESS_DEFINITION_KEY_VERSION(GLOBAL_COLUMN_FAMILY, 43),
  PROCESS_DEFINITION_KEY_VERSION_ID(GLOBAL_COLUMN_FAMILY, 44),
  DEPLOYMENT_AND_DEFINITION(GLOBAL_COLUMN_FAMILY, 45),
  PROCESS_DEFINITION_KEY_LASTER_VERSION(GLOBAL_COLUMN_FAMILY, 46),
  START_EVENT_MESSAGE_SUBSCRIPTION(GLOBAL_COLUMN_FAMILY, 47),
  START_EVENT_MESSAGE_SUBSCRIPTION_CORRELATION(GLOBAL_COLUMN_FAMILY, 48),
  START_EVENT_MESSAGE_SUBSCRIPTION_PROCESS_DEFINITION_KEY_CORRELATION(GLOBAL_COLUMN_FAMILY, 49),
  START_EVENT_SIGNAL_SUBSCRIPTION(GLOBAL_COLUMN_FAMILY, 50),
  START_EVENT_SIGNAL_SUBSCRIPTION_CORRELATION(GLOBAL_COLUMN_FAMILY, 51),
  START_EVENT_SIGNAL_SUBSCRIPTION_PROCESS_DEFINITION_KEY_CORRELATION(GLOBAL_COLUMN_FAMILY, 52),

  // 本地业务数据，需要进行迁移，如果集群变更(跟随 分区 resource id 变动)
  KEY(LOCAL_COLUMN_FAMILY, 80),
  PROCESS_POSITION(LOCAL_COLUMN_FAMILY, 81),
  RESOURCE_MAX(LOCAL_COLUMN_FAMILY, 82),
  RESOURCE(LOCAL_COLUMN_FAMILY, 83),
  RESOURCE_ALL(LOCAL_COLUMN_FAMILY, 84),
  EXECUTION_INSTANCE(LOCAL_COLUMN_FAMILY, 85),
  EXECUTION_PARENT_INSTANCE(LOCAL_COLUMN_FAMILY, 86),
  EXECUTION_INSTANCE_SEQUENCE_COUNTER(LOCAL_COLUMN_FAMILY, 87),
  PROCESS_INSTANCE(LOCAL_COLUMN_FAMILY, 88),
  VARIABLE(LOCAL_COLUMN_FAMILY, 89),
  USER_TASK(LOCAL_COLUMN_FAMILY, 91),
  INCIDENT(LOCAL_COLUMN_FAMILY, 92),
  INCIDENT_TYPE_MAPPING(LOCAL_COLUMN_FAMILY, 93),
  ASYNC_REQUEST(LOCAL_COLUMN_FAMILY, 94),

  PROCESS_INSTANCE_CHILDREN(LOCAL_COLUMN_FAMILY, 95),

  BATCH(LOCAL_COLUMN_FAMILY, 96),
  JOB(LOCAL_COLUMN_FAMILY, 97),
  TIMER(LOCAL_COLUMN_FAMILY, 98),
  TIMER_START_EVENT(LOCAL_COLUMN_FAMILY, 99),
  TIMER_ACTIVITY(LOCAL_COLUMN_FAMILY, 100),
  TIMER_DUE_DATE(LOCAL_COLUMN_FAMILY, 101),
  DELAY_EVENT_COMMAND(LOCAL_COLUMN_FAMILY, 102),
  HISTORY_CLEANUP(LOCAL_COLUMN_FAMILY, 103),
  HISTORY_CLEANUP_DUE_DATE(LOCAL_COLUMN_FAMILY, 104),
  MESSAGE_SUBSCRIPTION(LOCAL_COLUMN_FAMILY, 105),
  MESSAGE_SUBSCRIPTION_CORRELATION(LOCAL_COLUMN_FAMILY, 106),
  MESSAGE_SUBSCRIPTION_ACTIVITY_INSTANCE_CORRELATION(LOCAL_COLUMN_FAMILY, 107),
  MESSAGE_CORRELATION(LOCAL_COLUMN_FAMILY, 108),

  BATCH_AFTER_RECORD(LOCAL_COLUMN_FAMILY, 109),

  JOB_ACTIVITY(LOCAL_COLUMN_FAMILY, 110),
  JOB_UNACTIVITY(LOCAL_COLUMN_FAMILY, 111),
  SIGNAL_SUBSCRIPTION(LOCAL_COLUMN_FAMILY, 112),
  SIGNAL_SUBSCRIPTION_CORRELATION(LOCAL_COLUMN_FAMILY, 113),
  SIGNAL_SUBSCRIPTION_ACTIVITY_INSTANCE_CORRELATION(LOCAL_COLUMN_FAMILY, 114),
  SIGNAL_CORRELATION(LOCAL_COLUMN_FAMILY, 115),
  SIGNAL_CORRELATION_DETAIL(LOCAL_COLUMN_FAMILY, 116),
  JOB_DEADLINE(LOCAL_COLUMN_FAMILY, 117),
  JOB_CORRELATION(LOCAL_COLUMN_FAMILY, 118),

  DISTRIBUTE_SERIAL(LOCAL_COLUMN_FAMILY, 130),
  DISTRIBUTE_SERIAL_INDEX(LOCAL_COLUMN_FAMILY, 131),
  /** 加签关联列族：原活动实例 id → 加签任务 id（用户任务域） */
  ADD_SIGN_CORRELATION(LOCAL_COLUMN_FAMILY, 132),
  /** 活动定义索引列族：key = 流程定义 id + 活动定义 key + 活动实例 id（value 空），按定义+元素全局检索活动实例 */
  ACTIVITY_DEFINITION_INDEX(LOCAL_COLUMN_FAMILY, 119),

  // 历史归档数据（独立物理列族，与活跃数据隔离）：key 取反使升序遍历即实例 id 降序（最新完结在前）
  /** 历史归档摘要列族：key = ~实例 id，value = 流程实例终态记录透传编码（列表分页行） */
  HISTORY_ARCHIVE_INDEX(HISTORY_COLUMN_FAMILY, 133),
  /** 历史归档明细列族：key = 实例 id + 实体类型 + 实体 id，value = 各实体终态记录透传编码 */
  HISTORY_ARCHIVE_DETAIL(HISTORY_COLUMN_FAMILY, 134),
  ;
  private final PredefinedColumnFamily family;
  private final int virtualFamily;

  BusinessRepositoryColumnFamilies(final PredefinedColumnFamily family, final int virtualFamily) {
    this.family = family;
    this.virtualFamily = virtualFamily;
  }

  @Override
  public int entityFamily() {
    return family.getFamily();
  }

  @Override
  public byte[] entityFamilyName() {
    return family.getColumnFamilyName();
  }

  @Override
  public boolean enableTransfer() {
    return family.isEnableTransfer();
  }

  @Override
  public int virtualFamily() {
    return virtualFamily;
  }

  @Override
  public PredefinedColumnFamily[] allFamily() {
    return PredefinedColumnFamily.values();
  }

  @Override
  public ColumnFamilies[] allVirtualFamilies() {
    return values();
  }

  /**
   * 数据手术（合并/拆分）迁移列族集合：全部本地业务列族与历史归档列族，唯 {@link #PROCESS_POSITION} 除外——它是分区级单行处理水位，
   * 属主是本分区事件日志，被合并方的数值对接收方无意义，覆盖反而损坏接收方自身的水位。
   *
   * <p>KEY 列族（key 生成器）按资源 id 整型直接做 key，donor 与接收方行天然不相交，纯拷贝即完成接收方生成器越过被合并方
   * 已用最大值；RESOURCE_MAX/RESOURCE/RESOURCE_ALL 为预留列族（当前无读写方），空拷贝无害。历史归档列族 key 前半段是实例 id（高位编码分区资源
   * id），与本地业务列族同规则随分区归属迁移。
   */
  public static Set<BusinessRepositoryColumnFamilies> migrationFamilies() {
    return Arrays.stream(values())
        .filter(
            columnFamily ->
                (columnFamily.family == LOCAL_COLUMN_FAMILY
                        || columnFamily.family == HISTORY_COLUMN_FAMILY)
                    && columnFamily != PROCESS_POSITION)
        .collect(Collectors.toUnmodifiableSet());
  }
}
