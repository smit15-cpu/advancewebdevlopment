package ie.dbs.advancedwebdemo.product;

import ie.dbs.advancedwebdemo.product.Product;
import ie.dbs.advancedwebdemo.product.ProductRepository;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class ProductService {
    private final ProductRepository productRepository;
    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }
    public List<Product> getProducts() {
        return productRepository.findAll();
    }
    public Product getProductById(Long id) {
        return productRepository.findById(id);
    }
}