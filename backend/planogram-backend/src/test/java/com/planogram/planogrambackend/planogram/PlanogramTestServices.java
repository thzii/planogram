package com.planogram.planogrambackend.planogram;

import com.planogram.planogrambackend.planogram.mapper.PlanogramMapper;
import com.planogram.planogrambackend.planogram.repository.PlanogramConfigRepository;
import com.planogram.planogrambackend.planogram.repository.PlanogramProductRepository;
import com.planogram.planogrambackend.planogram.repository.PlanogramRepository;
import com.planogram.planogrambackend.planogram.service.PlanogramLifecyclePolicy;
import com.planogram.planogrambackend.planogram.service.PlanogramResponseAssembler;
import com.planogram.planogrambackend.planogram.service.PlanogramServiceImpl;
import com.planogram.planogrambackend.product.mapper.ProductReferenceImageResponseMapper;
import com.planogram.planogrambackend.product.repository.ProductRepository;
import com.planogram.planogrambackend.store.service.StoreAccessService;

final class PlanogramTestServices {
    private PlanogramTestServices() {}

    static PlanogramServiceImpl create(PlanogramRepository planograms,
                                      PlanogramProductRepository blocks,
                                      PlanogramConfigRepository configs,
                                      PlanogramMapper mapper,
                                      ProductRepository products,
                                      ProductReferenceImageResponseMapper images,
                                      StoreAccessService access) {
        return new PlanogramServiceImpl(planograms, blocks, configs, mapper, products,
                new PlanogramResponseAssembler(mapper, blocks, products, images), access,
                new PlanogramLifecyclePolicy(access, configs, blocks, products));
    }
}
