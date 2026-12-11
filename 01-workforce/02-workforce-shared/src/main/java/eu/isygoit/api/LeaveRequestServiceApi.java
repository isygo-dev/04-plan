package eu.isygoit.api;
import eu.isygoit.com.rest.api.IMappedCrudApi;
import eu.isygoit.dto.data.LeaveRequestDto;
import eu.isygoit.enums.LeaveRequestStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
public interface LeaveRequestServiceApi extends IMappedCrudApi<Long, LeaveRequestDto, LeaveRequestDto> {
    @PostMapping("/{id}/transition")
    ResponseEntity<LeaveRequestDto> transition(@PathVariable("id") Long id,
            @RequestParam("status") LeaveRequestStatus status, @RequestParam(value = "comment", required = false) String comment);
}
