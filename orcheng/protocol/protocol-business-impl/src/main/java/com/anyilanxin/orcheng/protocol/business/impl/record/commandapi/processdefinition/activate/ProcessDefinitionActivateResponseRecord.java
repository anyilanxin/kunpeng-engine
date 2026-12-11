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
package com.anyilanxin.orcheng.protocol.business.impl.record.commandapi.processdefinition.activate;

import com.anyilanxin.orcheng.protocol.business.record.commandapi.record.processdefinition.activate.ProcessDefinitionActivateResponseRecordValue;
import com.anyilanxin.orcheng.protocol.common.UnifiedRecordValue;
import com.anyilanxin.orcheng.structpack.AutoDeclareProperties;

/**
 * 流程定义激活响应 Record。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
@AutoDeclareProperties
public class ProcessDefinitionActivateResponseRecord
    extends UnifiedRecordValue<ProcessDefinitionActivateResponseRecord>
    implements ProcessDefinitionActivateResponseRecordValue {
  public ProcessDefinitionActivateResponseRecord() {
    super(1);
  }
}
