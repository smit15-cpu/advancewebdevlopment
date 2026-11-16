package ie.dbs.advancedwebdemo.product;

import ie.dbs.advancedwebdemo.product.Product;
import org.springframework.stereotype.Repository;
import java.util.ArrayList;
import java.util.List;
@Repository
public class ProductRepository {
    private final List<Product> products = new ArrayList<>();
    public ProductRepository() {
        products.add(
                new Product(1L, "Laptop", 1000)
        );
        products.add(
                new Product(2L, "Keyboard", 50)
        );
        products.add(
                new Product(3L, "Mouse", 25)
        );
    }
    public List<Product> findAll() {
        return products;
    }
    public Product findById(Long id) {
        for (Product product : products) {
            if (product.getId().equals(id)) {
                return product;
            }
        }
        return null;
    }
}