package pe.edu.utp.crisol.catalog.web.dto;

import pe.edu.utp.crisol.catalog.domain.Product;

import java.math.BigDecimal;

public record ProductResponse(
        Integer idProducto,
        String codigo,
        String titulo,
        String descripcion,
        String categoria,
        BigDecimal precioReferencial,
        boolean disponible) {

    public static ProductResponse from(Product product) {
        return new ProductResponse(product.getId(), product.getCode(), product.getTitle(),
                product.getDescription(), product.getCategory(), product.getReferencePrice(), product.isAvailable());
    }
}
