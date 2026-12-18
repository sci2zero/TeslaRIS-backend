package rs.teslaris.exporter.service.interfaces;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import rs.teslaris.exporter.dto.CommonExportFailureDTO;
import rs.teslaris.exporter.dto.CommonExportStateDTO;

@Service
public interface CommonExportStateService {

    List<CommonExportStateDTO> getExportStates();

    Page<CommonExportFailureDTO> getExportFailures(String entityType, Pageable pageable);
}
