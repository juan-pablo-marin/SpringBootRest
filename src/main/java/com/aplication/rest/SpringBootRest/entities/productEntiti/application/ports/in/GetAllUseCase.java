package com.aplication.rest.SpringBootRest.entities.productEntiti.application.ports.in;

import com.aplication.rest.SpringBootRest.entities.productEntiti.domain.dto.ProductDTO;

import java.util.List;

public interface GetAllUseCase {

    List<ProductDTO> finAll();
}


