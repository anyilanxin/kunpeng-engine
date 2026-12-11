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

import jakarta.mail.*;
import jakarta.mail.event.MessageCountAdapter;
import jakarta.mail.event.MessageCountEvent;
import java.util.function.Consumer;
import org.eclipse.angus.mail.imap.IdleManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class IdleManagerHandler implements Runnable {

  private static final Logger LOG = LoggerFactory.getLogger(IdleManagerHandler.class);
  private IdleManager idleManager;
  private Folder imapFolder;

  private Consumer<EmailWatchServiceSubscriptionEvent> callback;

  public IdleManagerHandler(
      IdleManager idleManager,
      Folder imapFolder,
      Consumer<EmailWatchServiceSubscriptionEvent> callback) {
    this.idleManager = idleManager;
    this.imapFolder = imapFolder;
    this.callback = callback;
  }

  @Override
  public void run() {
    LOG.info("Start long poll cycle");
    try {
      imapFolder.addMessageCountListener(
          new MessageCountAdapter() {
            public void messagesAdded(MessageCountEvent ev) {
              Folder folder = (Folder) ev.getSource();
              Message[] msgs = ev.getMessages();
              LOG.info(
                  "Email(s) received in folder: "
                      + folder
                      + " with "
                      + msgs.length
                      + " new message(s)");

              for (Message message : msgs) {
                EmailMessageHandler.parseEmailAndSendtoCamunda(message, callback);
              }

              try {
                // set msgs to SEEN and process new messages
                folder.setFlags(msgs, new Flags(Flags.Flag.SEEN), true);
                idleManager.watch(folder); // keep watching for new messages
              } catch (MessagingException mex) {
                LOG.error("Error on starting new watch " + mex);
              }
            }
          });
      idleManager.watch(imapFolder);
    } catch (Exception e) {
      e.printStackTrace();
    }
  }
}
