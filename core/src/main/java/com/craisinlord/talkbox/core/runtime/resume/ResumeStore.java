package com.craisinlord.talkbox.core.runtime.resume;

import java.util.Optional;

public interface ResumeStore {
    ResumeStore NONE = new ResumeStore() {
        @Override
        public Optional<ResumePoint> find(String key) {
            return Optional.empty();
        }

        @Override
        public void save(ResumePoint point) {}

        @Override
        public boolean clear(String key) {
            return false;
        }
    };

    Optional<ResumePoint> find(String key);

    void save(ResumePoint point);

    boolean clear(String key);
}
