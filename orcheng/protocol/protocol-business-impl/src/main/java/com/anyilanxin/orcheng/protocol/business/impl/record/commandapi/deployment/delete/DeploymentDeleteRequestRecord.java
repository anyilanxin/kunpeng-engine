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
package com.anyilanxin.orcheng.protocol.business.impl.record.commandapi.deployment.delete;

import com.anyilanxin.orcheng.protocol.business.record.commandapi.record.deployment.delete.DeploymentDeleteRequestRecordValue;
import com.anyilanxin.orcheng.protocol.common.UnifiedRecordValue;
import com.anyilanxin.orcheng.structpack.AutoDeclareProperties;
import com.anyilanxin.orcheng.structpack.property.LongProperty;

/**
 * 部署删除请求 Record。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
@AutoDeclareProperties
public class DeploymentDeleteRequestRecord extends UnifiedRecordValue<DeploymentDeleteRequestRecord>
    implements DeploymentDeleteRequestRecordValue {
  private final LongProperty deploymentIdProp = new LongProperty(1, "deployment_Id");

  public DeploymentDeleteRequestRecord() {
    super(1);
    declareProperty(deploymentIdProp);
  }

  @Override
  public DeploymentDeleteRequestRecordValue setDeploymentId(final long deploymentId) {
    deploymentIdProp.setValue(deploymentId);
    return this;
  }
}
