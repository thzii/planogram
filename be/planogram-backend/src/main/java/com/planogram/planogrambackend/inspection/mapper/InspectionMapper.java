package com.planogram.planogrambackend.inspection.mapper;

import com.planogram.planogrambackend.inspection.document.AnalysisSession;
import com.planogram.planogrambackend.inspection.dto.response.AnalyzeResponse;
import com.planogram.planogrambackend.inspection.dto.response.SessionResultResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface InspectionMapper {

    @Mapping(target = "message", ignore = true)
    AnalyzeResponse toAnalyzeResponse(AnalysisSession session);

    @Mapping(target = "planogramId", source = "context.planogramId")
    @Mapping(target = "originalImageUrl", source = "mediaAsset.originalImageUrl")
    @Mapping(target = "resultImageUrl", source = "mediaAsset.resultImageUrl")
    SessionResultResponse toSessionResultResponse(AnalysisSession session);
}
