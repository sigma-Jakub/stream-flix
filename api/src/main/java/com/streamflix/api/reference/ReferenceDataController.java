package com.streamflix.api.reference;

import com.streamflix.api.common.Page;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.*;


@RestController
@RequestMapping("/v1")
public class ReferenceDataController
{
    private final ReferenceDataService referenceDataService;

    public ReferenceDataController(ReferenceDataService referenceDataService)
    {
        this.referenceDataService = referenceDataService;
    }

    @GetMapping("/genres")
    public Page<Genre> listGenres(
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size)
    {
        return this.referenceDataService.listGenres(page, size);
    }

    @GetMapping("/viewing-guidelines")
    public Page<ViewingGuideline> listViewingGuidelines(
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size)
    {
        return this.referenceDataService.listViewingGuidelines(page, size);
    }

    @GetMapping("/age-classifications")
    public Page<AgeClassification> listAgeClassifications(
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size)
    {
        return this.referenceDataService.listAgeClassifications(page, size);
    }
}
