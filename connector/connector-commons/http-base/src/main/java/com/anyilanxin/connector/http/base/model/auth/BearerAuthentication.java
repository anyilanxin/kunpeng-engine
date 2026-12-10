/*
 * Copyright Camunda Services GmbH and/or licensed to Camunda Services GmbH
 * Copyright © 2026 anyilanxin zxh (anyilanxin@aliyun.com)
 * under one or more contributor license agreements. Licensed under a proprietary license.
 * See the License.txt file for more information. You may not use this file
 * except in compliance with the proprietary license.
 */
package com.anyilanxin.connector.http.base.model.auth;

import com.anyilanxin.connector.api.annotation.Expression;
import com.anyilanxin.connector.generator.java.annotation.TemplateProperty;
import com.anyilanxin.connector.generator.java.annotation.TemplateSubType;
import jakarta.validation.constraints.NotEmpty;

@TemplateSubType(id = BearerAuthentication.TYPE, label = "Bearer token")
public record BearerAuthentication(
    @Expression @NotEmpty @TemplateProperty(group = "authentication", label = "Bearer token")
        String token)
    implements Authentication {

  @TemplateProperty(ignore = true)
  public static final String TYPE = "bearer";
}
