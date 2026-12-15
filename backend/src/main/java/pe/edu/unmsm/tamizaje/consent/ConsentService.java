package pe.edu.unmsm.tamizaje.consent;

import java.time.Instant;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.unmsm.tamizaje.config.ApiException;

@Service
public class ConsentService {
    public record Status(boolean accepted, String version, Instant acceptedAt, Instant revokedAt,
                         String currentVersion, boolean upToDate) {}

    private final ConsentRepository repo;
    private final ConsentDocuments documents;
    private final String currentVersion;

    public ConsentService(ConsentRepository repo, ConsentDocuments documents,
                          @Value("${app.consent.current-version}") String currentVersion) {
        this.repo = repo;
        this.documents = documents;
        this.currentVersion = currentVersion;
        documents.load(currentVersion); // fail fast when the text of the current version is missing
    }

    public ConsentDocuments.Document currentDocument() { return documents.load(currentVersion); }

    public Status status(UUID userId) {
        return repo.findFirstByUserIdOrderByAcceptedAtDesc(userId)
                .map(c -> {
                    boolean accepted = c.getRevokedAt() == null;
                    return new Status(accepted, c.getVersion(), c.getAcceptedAt(), c.getRevokedAt(),
                            currentVersion, accepted && currentVersion.equals(c.getVersion()));
                })
                .orElse(new Status(false, null, null, null, currentVersion, false));
    }

    /** True when the user has a non-revoked consent of the current text version. */
    public boolean hasCurrent(UUID userId) { return status(userId).upToDate(); }

    @Transactional
    public Status accept(UUID userId, String version) {
        if (!currentVersion.equals(version)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VERSION_CONSENTIMIENTO_INVALIDA",
                    "La versión del consentimiento no es la vigente.");
        }
        if (!hasCurrent(userId)) repo.save(new Consent(userId, version));
        return status(userId);
    }

    @Transactional
    public void revoke(UUID userId) {
        repo.findByUserIdAndRevokedAtIsNull(userId).forEach(Consent::revoke);
    }
}
