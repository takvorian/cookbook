package de.tiktak.cookbook.category;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.tiktak.cookbook.common.InvalidInputException;
import de.tiktak.cookbook.common.NotFoundException;

@Service
@Transactional
public class CategoryService {

    private final CategoryRepository categories;

    public CategoryService(CategoryRepository categories) {
        this.categories = categories;
    }

    @Transactional(readOnly = true)
    public List<Category> findAll() {
        return categories.findAllByOrderByNameAsc();
    }

    public Category create(String name) {
        String normalized = normalize(name);
        if (categories.findByNameIgnoreCase(normalized).isPresent()) {
            throw new InvalidInputException("error.category.duplicate", normalized);
        }
        return categories.save(new Category(normalized));
    }

    public void delete(long id) {
        Category category = categories.findById(id)
                .orElseThrow(() -> new NotFoundException("error.category.notFound", id));
        categories.delete(category);
    }

    /** Resolves category names to entities, creating missing categories on the fly. */
    public Set<Category> resolve(Collection<String> names) {
        Set<Category> resolved = new LinkedHashSet<>();
        names.stream()
                .filter(name -> name != null && !name.isBlank())
                .map(CategoryService::normalize)
                .distinct()
                .map(this::findOrCreate)
                .forEach(resolved::add);
        return resolved;
    }

    private Category findOrCreate(String name) {
        return categories.findByNameIgnoreCase(name)
                .orElseGet(() -> categories.save(new Category(name)));
    }

    private static String normalize(String name) {
        String trimmed = name == null ? "" : name.strip();
        if (trimmed.isEmpty() || trimmed.length() > Category.MAX_NAME_LENGTH) {
            throw new InvalidInputException("error.category.invalidName");
        }
        return trimmed;
    }
}
