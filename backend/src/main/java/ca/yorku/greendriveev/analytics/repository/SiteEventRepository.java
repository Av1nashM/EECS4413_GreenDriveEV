package ca.yorku.greendriveev.analytics.repository;

import ca.yorku.greendriveev.analytics.entity.EventType;
import ca.yorku.greendriveev.analytics.entity.SiteEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface SiteEventRepository extends JpaRepository<SiteEvent, Long> {

    List<SiteEvent> findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(LocalDateTime from, LocalDateTime to);

    boolean existsByTypeAndVisitorKeyAndPathAndCreatedAtAfter(
            EventType type, String visitorKey, String path, LocalDateTime after);
}
