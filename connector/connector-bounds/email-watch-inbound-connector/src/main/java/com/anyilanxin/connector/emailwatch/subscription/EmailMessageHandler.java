/*
 * Copyright camunda-community-hub contributors
 * Copyright © 2026 anyilanxin zxh (anyilanxin@aliyun.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.anyilanxin.connector.emailwatch.subscription;

import jakarta.mail.BodyPart;
import jakarta.mail.Message;
import jakarta.mail.Multipart;
import java.util.ArrayList;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class EmailMessageHandler {
  private static final Logger LOG = LoggerFactory.getLogger(EmailMessageHandler.class);

  public static void parseEmailAndSendtoCamunda(
      Message message, Consumer<EmailWatchServiceSubscriptionEvent> callback) {
    try {
      LOG.info("From " + message.getFrom());
      LOG.info("Reply to " + message.getReplyTo());
      LOG.info("Subject " + message.getSubject());

      Object[] emailBody = null;

      Object content = message.getContent();
      if (content instanceof String) {
        LOG.info("Body " + content);
        emailBody = new Object[] {content};
      } else if (content instanceof Multipart multiPart) {
        ArrayList parts = new ArrayList<Object>();

        for (int i = 0; i < multiPart.getCount(); i++) {
          BodyPart bodyPart = multiPart.getBodyPart(i);
          if (bodyPart.isMimeType("text/plain")) {
            parts.add(bodyPart.getContent());
            LOG.info("Body  - ", bodyPart.getContent());
          }

          if (bodyPart.isMimeType("multipart/alternative")) {
            Multipart subMulti = (Multipart) bodyPart.getContent();
            for (int z = 0; z < subMulti.getCount(); z++) {
              BodyPart subMultiBodyPart = subMulti.getBodyPart(z);
              if (subMultiBodyPart.isMimeType("text/plain")) {
                parts.add(subMultiBodyPart.getContent());
                LOG.info("Sub Body - ", subMultiBodyPart.getContent());
              }
            }
          }
        }
        emailBody = parts.toArray(Object[]::new);
      }

      EmailWatchServiceSubscriptionEvent ewsse =
          new EmailWatchServiceSubscriptionEvent(
              message.getFrom(), message.getReplyTo(), message.getSubject(), emailBody);
      callback.accept(ewsse);
    } catch (Exception e) {
      e.printStackTrace();
    }
  }
}
