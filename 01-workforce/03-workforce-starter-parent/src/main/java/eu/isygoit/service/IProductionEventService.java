package eu.isygoit.service;

import eu.isygoit.model.ProductionEvent;

import java.util.List;

public interface IProductionEventService {
    ProductionEvent create(String tenant, ProductionEvent event);

    ProductionEvent update(String tenant, ProductionEvent event);

    List<ProductionEvent> listBySchedule(String tenant, Long scheduleId);

    ProductionEvent apply(String tenant, Long id);
}
