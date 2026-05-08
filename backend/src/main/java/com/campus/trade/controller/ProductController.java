package com.campus.trade.controller;

import com.campus.trade.dto.AdminDtos;
import com.campus.trade.dto.ProductDtos;
import com.campus.trade.model.UserInfo;
import com.campus.trade.service.ProductService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    @GetMapping
    public List<ProductDtos.ProductCard> list(@RequestParam(required = false) String keyword,
                                              @RequestParam(required = false) Long categoryId,
                                              @RequestParam(required = false) String status,
                                              @RequestParam(required = false) String listingType,
                                              @RequestParam(required = false) String sortBy,
                                              @RequestParam(required = false) String sortDir,
                                              @RequestParam(defaultValue = "false") boolean mine,
                                              @AuthenticationPrincipal UserInfo currentUser) {
        return productService.listProducts(keyword, categoryId, status, listingType, mine, currentUser, sortBy, sortDir);
    }

    @GetMapping("/pending")
    @PreAuthorize("hasRole('ADMIN')")
    public List<ProductDtos.ProductCard> pending() {
        return productService.pendingProducts();
    }

    @GetMapping("/{productId}")
    public ProductDtos.ProductDetail detail(@PathVariable Long productId,
                                            @AuthenticationPrincipal UserInfo currentUser) {
        return productService.getProduct(productId, currentUser);
    }

    @GetMapping("/{productId}/image")
    public ResponseEntity<byte[]> image(@PathVariable Long productId,
                                        @AuthenticationPrincipal UserInfo currentUser) {
        ProductService.ProductImagePayload payload = productService.loadImage(productId, currentUser);
        MediaType mediaType = payload.imageType() == null
            ? MediaType.APPLICATION_OCTET_STREAM
            : MediaType.parseMediaType(payload.imageType());
        return ResponseEntity.ok().contentType(mediaType).body(payload.content());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ProductDtos.ProductDetail create(@AuthenticationPrincipal UserInfo currentUser,
                                            @Valid @ModelAttribute ProductDtos.ProductForm form) {
        return productService.createProduct(currentUser, form);
    }

    @PutMapping(value = "/{productId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ProductDtos.ProductDetail update(@PathVariable Long productId,
                                            @AuthenticationPrincipal UserInfo currentUser,
                                            @Valid @ModelAttribute ProductDtos.ProductForm form) {
        return productService.updateProduct(productId, currentUser, form);
    }

    @DeleteMapping("/{productId}")
    public void delete(@PathVariable Long productId,
                       @AuthenticationPrincipal UserInfo currentUser) {
        productService.deleteProduct(productId, currentUser);
    }

    @PutMapping("/{productId}/audit")
    @PreAuthorize("hasRole('ADMIN')")
    public ProductDtos.ProductDetail audit(@PathVariable Long productId,
                                           @Valid @RequestBody AdminDtos.AuditRequest request,
                                           @AuthenticationPrincipal UserInfo currentUser) {
        return productService.auditProduct(productId, request, currentUser);
    }
}
