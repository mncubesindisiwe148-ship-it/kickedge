package com.kickedge.service;

import java.io.IOException;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/** Desktop mode only: opens the default browser on the app once it has started. */
@Component
@ConditionalOnProperty(prefix = "kickedge", name = "open-browser", havingValue = "true")
public class BrowserLauncher {

    private static final Logger log = LoggerFactory.getLogger(BrowserLauncher.class);
    private final Environment env;

    public BrowserLauncher(Environment env) {
        this.env = env;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void open() {
        String url = "http://localhost:" + env.getProperty("server.port", "8080");
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        try {
            if (os.contains("win")) {
                new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", url).start();
            } else if (os.contains("mac")) {
                new ProcessBuilder("open", url).start();
            } else {
                new ProcessBuilder("xdg-open", url).start();
            }
            log.info("KickEdge is running at {}  (close this window to stop it)", url);
        } catch (IOException e) {
            log.warn("Could not open the browser automatically. Open {} yourself.", url);
        }
    }
}
