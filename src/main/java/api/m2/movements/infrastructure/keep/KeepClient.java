package api.m2.movements.infrastructure.keep;

import api.m2.movements.dto.keep.KeepFile;
import api.m2.movements.dto.keep.KeepFolder;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpEntity;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

import java.util.List;

@HttpExchange
public interface KeepClient {

    String KEY_HEADER = "X-API-Key";

    @GetExchange("/v1/connected/folders")
    List<KeepFolder> folders(@RequestHeader(KEY_HEADER) String key);

    @PostExchange(value = "/v1/connected/folders/{id}/files", contentType = MediaType.MULTIPART_FORM_DATA_VALUE)
    KeepFile upload(@RequestHeader(KEY_HEADER) String key, @PathVariable("id") Long folderId,
                    @RequestPart("file") HttpEntity<Resource> file);
}
