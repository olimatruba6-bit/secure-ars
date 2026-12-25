package jo.edu.aabu.ars.web;

import jo.edu.aabu.ars.dto.Dtos.GradeAuditRow;
import jo.edu.aabu.ars.dto.Dtos.PageResult;
import jo.edu.aabu.ars.dto.Dtos.SecurityEventRow;
import jo.edu.aabu.ars.service.AuditorService;
import org.springframework.web.bind.annotation.*;

/** FR07. GET only: the auditor has no write endpoint. Role AUDITOR enforced in SecurityConfig. */
@RestController
@RequestMapping("/api/auditor")
public class AuditorController {
    private final AuditorService service;

    public AuditorController(AuditorService service) { this.service = service; }

    @GetMapping("/events")
    public PageResult<SecurityEventRow> events(@RequestParam(required = false) String type,
                                               @RequestParam(required = false) String outcome,
                                               @RequestParam(required = false) String actor,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size) {
        return service.events(type, outcome, actor, page, size);
    }

    @GetMapping("/grade-audit")
    public PageResult<GradeAuditRow> gradeAudit(@RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        return service.gradeAudit(page, size);
    }
}
