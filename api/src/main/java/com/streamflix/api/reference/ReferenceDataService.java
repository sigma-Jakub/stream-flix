package com.streamflix.api.reference;

import com.streamflix.api.common.Page;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ReferenceDataService
{
    private final ReferenceDataRepository referenceDataRepository;

    public ReferenceDataService(ReferenceDataRepository referenceDataRepository)
    {
        this.referenceDataRepository = referenceDataRepository;
    }

    public Page<Genre> listGenres(int page, int size)
    {
        int totalElements = this.referenceDataRepository.countGenres();
        List<Genre> content = this.referenceDataRepository.findGenres(page, size);

        return Page.of(content, page, size, totalElements);
    }

    public Page<ViewingGuideline> listViewingGuidelines(int page, int size)
    {
        int totalElements = this.referenceDataRepository.countViewingGuidelines();
        List<ViewingGuideline> content = this.referenceDataRepository.findViewingGuidelines(page, size);

        return Page.of(content, page, size, totalElements);
    }

    public Page<AgeClassification> listAgeClassifications(int page, int size)
    {
        int totalElements = this.referenceDataRepository.countAgeClassifications();
        List<AgeClassification> content = this.referenceDataRepository.findAgeClassifications(page, size);

        return Page.of(content, page, size, totalElements);
    }
}
