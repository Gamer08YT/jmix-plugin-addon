package de.bytestore.plugin.store.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

import java.nio.file.Path;

@ConfigurationProperties(prefix = "jmix.store")
public class PluginStoreProperties {
    private boolean enabled = true;
    private String currency = "EUR";
    private final Feature paidPlugins = new Feature();
    private final Feature developerPortal = new Feature();
    private final Auth auth = new Auth();
    private final Pagination pagination = new Pagination();
    private final Uploads uploads = new Uploads();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public Feature getPaidPlugins() {
        return paidPlugins;
    }

    public Feature getDeveloperPortal() {
        return developerPortal;
    }

    public Auth getAuth() {
        return auth;
    }

    public Pagination getPagination() {
        return pagination;
    }

    public Uploads getUploads() {
        return uploads;
    }

    public static class Feature {
        private boolean enabled = true;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }
    }

    public static class Auth {
        private boolean enabled;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }
    }

    public static class Pagination {
        private int defaultPageSize = 20;
        private int maxPageSize = 100;

        public int getDefaultPageSize() {
            return defaultPageSize;
        }

        public void setDefaultPageSize(int defaultPageSize) {
            this.defaultPageSize = defaultPageSize;
        }

        public int getMaxPageSize() {
            return maxPageSize;
        }

        public void setMaxPageSize(int maxPageSize) {
            this.maxPageSize = maxPageSize;
        }
    }

    public static class Uploads {
        private boolean enabled = true;
        private DataSize maxFileSize = DataSize.ofMegabytes(10);
        private DataSize maxExpandedArchiveSize = DataSize.ofMegabytes(100);
        private Path directory = Path.of("plugin-store", "uploads");

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public DataSize getMaxFileSize() {
            return maxFileSize;
        }

        public void setMaxFileSize(DataSize maxFileSize) {
            this.maxFileSize = maxFileSize;
        }

        public DataSize getMaxExpandedArchiveSize() {
            return maxExpandedArchiveSize;
        }

        public void setMaxExpandedArchiveSize(DataSize maxExpandedArchiveSize) {
            this.maxExpandedArchiveSize = maxExpandedArchiveSize;
        }

        public Path getDirectory() {
            return directory;
        }

        public void setDirectory(Path directory) {
            this.directory = directory;
        }
    }
}