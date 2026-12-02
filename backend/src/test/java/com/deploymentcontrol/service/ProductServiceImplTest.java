package com.deploymentcontrol.service;

import com.deploymentcontrol.dto.request.ProductRequest;
import com.deploymentcontrol.dto.response.ProductResponse;
import com.deploymentcontrol.entity.Product;
import com.deploymentcontrol.mapper.ProductMapper;
import com.deploymentcontrol.repository.ProductRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceImplTest {

    @Mock
    private ProductRepository productRepository;

    @Spy
    private ProductMapper productMapper = new ProductMapper();

    @InjectMocks
    private ProductServiceImpl productService;

    private static ProductRequest request(String name, double price, int stock) {
        ProductRequest request = new ProductRequest();
        request.setName(name);
        request.setDescription("desc " + name);
        request.setPrice(price);
        request.setStock(stock);
        return request;
    }

    private static Product product(long id, String name) {
        return Product.builder().id(id).name(name).description("desc " + name).price(10.5).stock(3).build();
    }

    @Test
    void createGuardaElProductoYDevuelveLaRespuesta() {
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> {
            Product toSave = invocation.getArgument(0);
            toSave.setId(1L);
            return toSave;
        });

        ProductResponse response = productService.create(request("Teclado", 10.5, 3));

        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getName()).isEqualTo("Teclado");
        assertThat(response.getPrice()).isEqualTo(10.5);
        assertThat(response.getStock()).isEqualTo(3);
    }

    @Test
    void findAllMapeaTodosLosProductos() {
        when(productRepository.findAll()).thenReturn(List.of(product(1, "A"), product(2, "B")));

        List<ProductResponse> result = productService.findAll();

        assertThat(result).extracting(ProductResponse::getName).containsExactly("A", "B");
    }

    @Test
    void findByIdDevuelveElProductoExistente() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(product(1, "A")));

        assertThat(productService.findById(1L).getName()).isEqualTo("A");
    }

    @Test
    void findByIdLanzaExcepcionSiNoExiste() {
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.findById(99L))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void updateActualizaLosCamposDelProducto() {
        Product existing = product(1, "A");
        when(productRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(productRepository.save(existing)).thenReturn(existing);

        ProductResponse response = productService.update(1L, request("Nuevo", 20.0, 7));

        assertThat(response.getName()).isEqualTo("Nuevo");
        assertThat(response.getPrice()).isEqualTo(20.0);
        assertThat(response.getStock()).isEqualTo(7);
    }

    @Test
    void updateLanzaExcepcionSiNoExiste() {
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.update(99L, request("X", 1.0, 1)))
                .isInstanceOf(EntityNotFoundException.class);
        verify(productRepository, never()).save(any());
    }

    @Test
    void deleteEliminaElProductoExistente() {
        when(productRepository.existsById(1L)).thenReturn(true);

        productService.delete(1L);

        verify(productRepository).deleteById(1L);
    }

    @Test
    void deleteLanzaExcepcionSiNoExiste() {
        when(productRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> productService.delete(99L)).isInstanceOf(EntityNotFoundException.class);
        verify(productRepository, never()).deleteById(any());
    }
}
