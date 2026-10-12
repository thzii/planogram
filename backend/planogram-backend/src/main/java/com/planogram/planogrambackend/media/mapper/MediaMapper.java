package com.planogram.planogrambackend.media.mapper;

import com.planogram.planogrambackend.media.dto.response.UploadResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface MediaMapper {

    @Mapping(target = "fileUrl", source = "fileUrl")
    @Mapping(target = "message", constant = "Upload ảnh lên MinIO thành công")
    UploadResponse toUploadResponse(String fileUrl);
}