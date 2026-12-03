package pro.kayouba.sharevault.web.dto;

import jakarta.validation.constraints.Size;

public record DownloadRequest(@Size(max = 72) String password) {
}
