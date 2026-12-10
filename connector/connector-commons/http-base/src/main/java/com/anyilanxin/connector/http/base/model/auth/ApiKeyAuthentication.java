/*
 * Copyright Camunda Services GmbH and/or licensed to Camunda Services GmbH
 * Copyright © 2026 anyilanxin zxh (anyilanxin@aliyun.com)
 * under one or more contributor license agreements. Licensed under a proprietary license.
 * See the License.txt file for more information. You may not use this file
 * except in compliance with the proprietary license.
 */
package com.anyilanxin.connector.http.base.model.auth;

import com.anyilanxin.connector.api.annotation.Expression;
import com.anyilanxin.connector.generator.java.annotation.TemplateDiscriminatorProperty;
import com.anyilanxin.connector.generator.java.annotation.TemplateProperty;
import com.anyilanxin.connector.generator.java.annotation.TemplateSubType;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@TemplateDiscriminatorProperty(
    label = "API key",
    group = "authentication",
    name = "type",
    description = "Send API key in the header, or as parameter in the query parameters")
@TemplateSubType(id = ApiKeyAuthentication.TYPE, label = "API key")
public record ApiKeyAuthentication(
    @Expression
        @NotNull @TemplateProperty(
            group = "authentication",
            type = TemplateProperty.PropertyType.Dropdown,
            defaultValue = "headers",
            choices = {
              @TemplateProperty.DropdownPropertyChoice(value = "headers", label = "Headers"),
              @TemplateProperty.DropdownPropertyChoice(value = "query", label = "Query parameters")
            },
            description = "Choose type: Send API key in header or as query parameter.")
        ApiKeyLocation apiKeyLocation,
    @Expression @NotEmpty @TemplateProperty(group = "authentication", label = "API key name")
        String name,
    @Expression @NotEmpty @TemplateProperty(group = "authentication", label = "API key value")
        String value)
    implements Authentication {
  @TemplateProperty(ignore = true)
  public static final String TYPE = "apiKey";
}
