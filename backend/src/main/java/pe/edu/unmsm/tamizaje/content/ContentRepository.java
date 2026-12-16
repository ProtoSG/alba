package pe.edu.unmsm.tamizaje.content;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContentRepository extends JpaRepository<ContentPiece, UUID> {
    List<ContentPiece> findAllByOrderByTitleAsc();
}
