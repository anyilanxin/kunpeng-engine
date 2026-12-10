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
import java.time.Duration;
import java.util.Properties;
import java.util.concurrent.*;
import java.util.function.Consumer;
import org.awaitility.Awaitility;
import org.eclipse.angus.mail.imap.IdleManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class EmailWatchServiceSubscription {
  private static final Logger LOG = LoggerFactory.getLogger(EmailWatchServiceSubscription.class);
  private Store store;
  private Session session;

  public EmailWatchServiceSubscription(
      String username,
      String password,
      String url,
      String port,
      String timeout,
      String folder,
      String pollingInterval,
      Consumer<EmailWatchServiceSubscriptionEvent> callback) {
    LOG.info("Activating EmailWatchService subscription");

    try {
      Properties props = new Properties();
      props.setProperty("mail.store.protocol", "imaps");
      props.setProperty("mail.imaps.host", url);
      props.setProperty("mail.imaps.port", port);
      props.setProperty("mail.imaps.connectiontimeout", timeout);
      props.setProperty("mail.imaps.usesocketchannels", "true");

      session = Session.getDefaultInstance(props);
      store = session.getStore();
      store.connect(username, password);

      Folder imapFolder = store.getFolder(folder);
      imapFolder.open(Folder.READ_WRITE);
      CheckEmailFolder.searchForUnreadEmails(imapFolder, callback);

    } catch (Exception e) {
      e.printStackTrace();
    }

    try {
      while (true) {
        Folder imapFolder = store.getFolder(folder);
        imapFolder.open(Folder.READ_WRITE);
        ExecutorService es = Executors.newCachedThreadPool();
        IdleManager idleManager = new IdleManager(session, es);
        IdleManagerHandler imapmh = new IdleManagerHandler(idleManager, imapFolder, callback);
        imapmh.run();
        Awaitility.await()
            .timeout(Duration.ofSeconds(Long.parseLong(pollingInterval)))
            .pollDelay(Duration.ofSeconds(Long.parseLong(pollingInterval) - 1))
            .until(() -> true);
        idleManager.stop();
        es.shutdown();
      }
    } catch (Exception e) {
      e.printStackTrace();
    }
  }

  public void stop() {
    LOG.info("Deactivating email watch service");
  }
}
