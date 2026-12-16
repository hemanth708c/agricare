package com.agricare.controller;

import com.agricare.service.DiseaseDetectionService;
import com.agricare.util.DBConnection;
import com.agricare.util.DatabaseInitializer;
import com.agricare.util.OAuthConfig;
import com.mysql.cj.jdbc.AbandonedConnectionCleanupThread;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

import javax.imageio.ImageIO;
import javax.imageio.spi.IIORegistry;
import javax.imageio.spi.ImageReaderSpi;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Driver;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Iterator;
import java.util.List;

/**
 * Initializes AgriCare configuration paths and ONNX Runtime model lifecycle with Tomcat,
 * and cleans up ImageIO/JDBC registrations on undeploy to prevent classloader leaks.
 */
@WebListener
public class AppContextListener implements ServletContextListener {

    private volatile Thread dbInitThread;

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        ServletContext ctx = sce.getServletContext();
        String realPath = ctx.getRealPath("/");
        if (realPath != null) {
            Path webRoot = Paths.get(realPath).toAbsolutePath().normalize();
            DBConnection.setBaseDir(webRoot.toString());
            OAuthConfig.setBaseDir(webRoot.toString());
            DiseaseDetectionService.configureBaseDir(webRoot.toString());
        }
        try {
            ImageIO.scanForPlugins();
            DiseaseDetectionService.getInstance();
        } catch (Throwable t) {
            System.err.println("[AgriCare] Non-fatal ML initialization warning: " + t.getMessage());
        }

        // Run schema check asynchronously with brief retries so Tomcat binds $PORT immediately
        Thread initThread = new Thread(() -> {
            for (int attempt = 1; attempt <= 3; attempt++) {
                if (DatabaseInitializer.ensureSchemaInitialized()) {
                    return;
                }
                try {
                    Thread.sleep(5000L);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }, "agricare-db-init");
        initThread.setDaemon(true);
        this.dbInitThread = initThread;
        initThread.start();
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        if (dbInitThread != null && dbInitThread.isAlive()) {
            dbInitThread.interrupt();
        }
        DiseaseDetectionService.getInstance().close();

        // Deregister ImageIO plugins loaded by this webapp classloader
        ClassLoader webappCl = Thread.currentThread().getContextClassLoader();
        IIORegistry registry = IIORegistry.getDefaultInstance();
        Iterator<ImageReaderSpi> readers = registry.getServiceProviders(ImageReaderSpi.class, false);
        List<ImageReaderSpi> toRemove = new ArrayList<>();
        while (readers.hasNext()) {
            ImageReaderSpi spi = readers.next();
            if (spi.getClass().getClassLoader() == webappCl) {
                toRemove.add(spi);
            }
        }
        for (ImageReaderSpi spi : toRemove) {
            registry.deregisterServiceProvider(spi);
        }

        // Deregister JDBC drivers loaded by this webapp classloader
        Enumeration<Driver> drivers = DriverManager.getDrivers();
        while (drivers.hasMoreElements()) {
            Driver driver = drivers.nextElement();
            if (driver.getClass().getClassLoader() == webappCl) {
                try {
                    DriverManager.deregisterDriver(driver);
                } catch (Exception ignored) {
                }
            }
        }
        AbandonedConnectionCleanupThread.checkedShutdown();
    }
}
