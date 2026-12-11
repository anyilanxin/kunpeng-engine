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
package com.anyilanxin.connector.filewatch.subscription;

import java.nio.file.*;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class WatchServiceSubscription {

  private static final Logger LOG = LoggerFactory.getLogger(WatchServiceSubscription.class);

  public WatchServiceSubscription(
      String eventToMonitor,
      String directory,
      String pollingInterval,
      Consumer<WatchServiceSubscriptionEvent> callback) {
    LOG.info("Activating WatcherService subscription");
    // listen to directory
    try {
      WatchService watchService = FileSystems.getDefault().newWatchService();
      Path path = Paths.get(directory);

      WatchKey watchKey =
          path.register(
              watchService,
              new WatchEvent.Kind[] {
                StandardWatchEventKinds.ENTRY_DELETE,
                StandardWatchEventKinds.ENTRY_CREATE,
                StandardWatchEventKinds.ENTRY_MODIFY
              });

      boolean isWatchKeyValid = true;

      while (isWatchKeyValid) {
        watchKey = watchService.poll(Long.parseLong(pollingInterval), TimeUnit.SECONDS);
        if (watchKey != null) {
          for (WatchEvent<?> event : watchKey.pollEvents()) {
            LOG.info(
                "Event kind : "
                    + event.kind()
                    + " - File : "
                    + event.context()
                    + " event to monitor: "
                    + eventToMonitor);
            if (event.kind().toString().equals(eventToMonitor)) {
              WatchServiceSubscriptionEvent wsse =
                  new WatchServiceSubscriptionEvent(
                      eventToMonitor, directory, event.context().toString());
              callback.accept(wsse);
            }
          }
          watchKey.reset();

        } else {
          LOG.info("No files during interval");
        }
      }

    } catch (Exception e) {
      LOG.error("Problem with connector " + e);
    }
  }

  public void stop() {
    LOG.info("Deactivating file watcher service");
  }
}
