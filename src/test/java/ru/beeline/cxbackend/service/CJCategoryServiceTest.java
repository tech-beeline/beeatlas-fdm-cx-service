package ru.beeline.cxbackend.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.beeline.cxbackend.domain.cj.CJCategory;
import ru.beeline.cxbackend.dto.CjCategoryCreateRequestDto;
import ru.beeline.cxbackend.dto.CjCategoryDto;
import ru.beeline.cxbackend.dto.CjCategoryTreeNodeDto;
import ru.beeline.cxbackend.dto.CjCategoryUpdateRequestDto;
import ru.beeline.cxbackend.exception.BadRequestException;
import ru.beeline.cxbackend.exception.NotFoundException;
import ru.beeline.cxbackend.repository.CJCategoryRelationRepository;
import ru.beeline.cxbackend.repository.CJCategoryRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Date;
import java.util.List;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class CJCategoryServiceTest {

    @Mock
    private CJCategoryRepository categoryRepository;

    @Mock
    private CJCategoryRelationRepository relationRepository;

    @InjectMocks
    private CJCategoryService service;

    @Test
    void list_returnsActiveWithParent() {
        when(categoryRepository.findByDeletedDateIsNullOrderByIdAsc()).thenReturn(List.of(
                category(1L, "Продажи", null),
                category(2L, "Онбординг", 1L)
        ));

        List<CjCategoryDto> categories = service.list();

        assertThat(categories).extracting(CjCategoryDto::getId).containsExactly(1L, 2L);
        assertThat(categories.get(0).getName()).isEqualTo("Продажи");
        assertThat(categories.get(0).getParentId()).isNull();
        assertThat(categories.get(1).getName()).isEqualTo("Онбординг");
        assertThat(categories.get(1).getParentId()).isEqualTo(1L);
    }

    @Test
    void list_empty() {
        when(categoryRepository.findByDeletedDateIsNullOrderByIdAsc()).thenReturn(List.of());

        assertThat(service.list()).isEmpty();
    }

    @Test
    void tree_buildsHierarchy() {
        when(categoryRepository.findByDeletedDateIsNullOrderByIdAsc()).thenReturn(List.of(
                category(1L, "Продажи", null),
                category(2L, "Онбординг", 1L),
                category(3L, "Шаг", 2L)
        ));

        List<CjCategoryTreeNodeDto> tree = service.tree();

        assertThat(tree).hasSize(1);
        assertThat(tree.get(0).getId()).isEqualTo(1L);
        assertThat(tree.get(0).getName()).isEqualTo("Продажи");
        assertThat(tree.get(0).getChildren()).extracting(CjCategoryTreeNodeDto::getId).containsExactly(2L);
        assertThat(tree.get(0).getChildren().get(0).getChildren()).extracting(CjCategoryTreeNodeDto::getId).containsExactly(3L);
        assertThat(tree.get(0).getChildren().get(0).getChildren().get(0).getChildren()).isEmpty();
    }

    @Test
    void tree_empty() {
        when(categoryRepository.findByDeletedDateIsNullOrderByIdAsc()).thenReturn(List.of());

        assertThat(service.tree()).isEmpty();
    }

    @Test
    void tree_rootsOrderedById() {
        when(categoryRepository.findByDeletedDateIsNullOrderByIdAsc()).thenReturn(List.of(
                category(1L, "А", null),
                category(3L, "Б", null)
        ));

        assertThat(service.tree()).extracting(CjCategoryTreeNodeDto::getId).containsExactly(1L, 3L);
    }

    @Test
    void create_rootCategory() {
        when(categoryRepository.existsByNameAndParentIdIsNullAndDeletedDateIsNull("Продажи")).thenReturn(false);
        when(categoryRepository.save(any())).thenAnswer(invocation -> {
            CJCategory category = invocation.getArgument(0);
            category.setId(7L);
            return category;
        });

        Long id = service.create(request("Продажи", null), 100L);

        assertThat(id).isEqualTo(7L);
        ArgumentCaptor<CJCategory> captor = ArgumentCaptor.forClass(CJCategory.class);
        verify(categoryRepository).save(captor.capture());
        assertThat(captor.getValue().getName()).isEqualTo("Продажи");
        assertThat(captor.getValue().getParentId()).isNull();
        assertThat(captor.getValue().getOwnerId()).isEqualTo(100L);
        assertThat(captor.getValue().getCreatedDate()).isNotNull();
        assertThat(captor.getValue().getLastModifiedDate()).isNotNull();
        assertThat(captor.getValue().getDeletedDate()).isNull();
    }

    @Test
    void create_childCategory() {
        when(categoryRepository.existsByIdAndDeletedDateIsNull(3L)).thenReturn(true);
        when(categoryRepository.existsByNameAndParentIdAndDeletedDateIsNull("Оплата", 3L)).thenReturn(false);
        when(categoryRepository.save(any())).thenAnswer(invocation -> {
            CJCategory category = invocation.getArgument(0);
            category.setId(8L);
            return category;
        });

        Long id = service.create(request("  Оплата  ", 3L), 55L);

        assertThat(id).isEqualTo(8L);
        ArgumentCaptor<CJCategory> captor = ArgumentCaptor.forClass(CJCategory.class);
        verify(categoryRepository).save(captor.capture());
        assertThat(captor.getValue().getName()).isEqualTo("Оплата");
        assertThat(captor.getValue().getParentId()).isEqualTo(3L);
        assertThat(captor.getValue().getOwnerId()).isEqualTo(55L);
    }

    @Test
    void create_blankName_returns400() {
        assertThatThrownBy(() -> service.create(request("  ", null), 1L))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Название категории не передано");
        verify(categoryRepository, never()).save(any());
    }

    @Test
    void create_missingOrDeletedParent_returns404() {
        when(categoryRepository.existsByIdAndDeletedDateIsNull(99L)).thenReturn(false);

        assertThatThrownBy(() -> service.create(request("Новая", 99L), 1L))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Родительская категория с id = 99 не найдена");
        verify(categoryRepository, never()).save(any());
    }

    @Test
    void create_duplicateAmongActive_returns400() {
        when(categoryRepository.existsByNameAndParentIdIsNullAndDeletedDateIsNull("Продажи")).thenReturn(true);

        assertThatThrownBy(() -> service.create(request("Продажи", null), 1L))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Категория с названием 'Продажи' уже существует на этом уровне");
        verify(categoryRepository, never()).save(any());
    }

    @Test
    void create_sameNameAsDeleted_allowsCreate() {
        when(categoryRepository.existsByNameAndParentIdIsNullAndDeletedDateIsNull("Продажи")).thenReturn(false);
        when(categoryRepository.save(any())).thenAnswer(invocation -> {
            CJCategory category = invocation.getArgument(0);
            category.setId(9L);
            return category;
        });

        Long id = service.create(request("Продажи", null), 7L);

        assertThat(id).isEqualTo(9L);
        verify(categoryRepository).save(any());
    }

    @Test
    void update_nameOnly_keepsParent() {
        CJCategory category = category(5L, "Старое", 2L);
        category.setOwnerId(10L);
        Date created = new Date(1_700_000_000_000L);
        category.setCreatedDate(created);
        when(categoryRepository.findByIdAndDeletedDateIsNull(5L)).thenReturn(Optional.of(category));
        when(categoryRepository.existsByNameAndParentIdAndDeletedDateIsNullAndIdNot("Новое", 2L, 5L)).thenReturn(false);

        service.update(5L, updateName("  Новое  "), 77L);

        assertThat(category.getName()).isEqualTo("Новое");
        assertThat(category.getParentId()).isEqualTo(2L);
        assertThat(category.getOwnerId()).isEqualTo(77L);
        assertThat(category.getCreatedDate()).isEqualTo(created);
        assertThat(category.getLastModifiedDate()).isNotNull();
        verify(categoryRepository).save(category);
    }

    @Test
    void update_parentOnly_keepsName() {
        CJCategory category = category(5L, "Старое", 2L);
        when(categoryRepository.findByIdAndDeletedDateIsNull(5L)).thenReturn(Optional.of(category));
        when(categoryRepository.findIdsByParentId(5L)).thenReturn(List.of());
        when(categoryRepository.existsByIdAndDeletedDateIsNull(4L)).thenReturn(true);
        when(categoryRepository.existsByNameAndParentIdAndDeletedDateIsNullAndIdNot("Старое", 4L, 5L)).thenReturn(false);

        CjCategoryUpdateRequestDto body = new CjCategoryUpdateRequestDto();
        body.setParentId(4L);
        service.update(5L, body, 12L);

        assertThat(category.getName()).isEqualTo("Старое");
        assertThat(category.getParentId()).isEqualTo(4L);
        assertThat(category.getOwnerId()).isEqualTo(12L);
    }

    @Test
    void update_nullParent_keepsParent() {
        CJCategory category = category(5L, "Старое", 2L);
        when(categoryRepository.findByIdAndDeletedDateIsNull(5L)).thenReturn(Optional.of(category));
        when(categoryRepository.existsByNameAndParentIdAndDeletedDateIsNullAndIdNot("Новое", 2L, 5L)).thenReturn(false);

        CjCategoryUpdateRequestDto body = new CjCategoryUpdateRequestDto();
        body.setName("Новое");
        body.setParentId(null);
        service.update(5L, body, 1L);

        assertThat(category.getName()).isEqualTo("Новое");
        assertThat(category.getParentId()).isEqualTo(2L);
    }

    @Test
    void update_missingOrDeletedCategory_returns404() {
        when(categoryRepository.findByIdAndDeletedDateIsNull(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(9L, updateName("Новое"), 1L))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Категория с id = 9 не найдена");
        verify(categoryRepository, never()).save(any());
    }

    @Test
    void update_missingOrDeletedParent_returns404() {
        when(categoryRepository.findByIdAndDeletedDateIsNull(5L)).thenReturn(Optional.of(category(5L, "Старое", null)));
        when(categoryRepository.findIdsByParentId(5L)).thenReturn(List.of());
        when(categoryRepository.existsByIdAndDeletedDateIsNull(99L)).thenReturn(false);

        CjCategoryUpdateRequestDto body = new CjCategoryUpdateRequestDto();
        body.setParentId(99L);
        assertThatThrownBy(() -> service.update(5L, body, 1L))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Родительская категория с id = 99 не найдена");
        verify(categoryRepository, never()).save(any());
    }

    @Test
    void update_selfParent_returns400() {
        when(categoryRepository.findByIdAndDeletedDateIsNull(5L)).thenReturn(Optional.of(category(5L, "Старое", null)));

        CjCategoryUpdateRequestDto body = new CjCategoryUpdateRequestDto();
        body.setParentId(5L);
        assertThatThrownBy(() -> service.update(5L, body, 1L))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Категория не может быть родителем самой себя или своего потомка");
        verify(categoryRepository, never()).save(any());
    }

    @Test
    void update_descendantParent_returns400() {
        when(categoryRepository.findByIdAndDeletedDateIsNull(1L)).thenReturn(Optional.of(category(1L, "Корень", null)));
        when(categoryRepository.findIdsByParentId(1L)).thenReturn(List.of(2L));
        when(categoryRepository.findIdsByParentId(2L)).thenReturn(List.of(3L));

        CjCategoryUpdateRequestDto body = new CjCategoryUpdateRequestDto();
        body.setParentId(3L);
        assertThatThrownBy(() -> service.update(1L, body, 1L))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Категория не может быть родителем самой себя или своего потомка");
        verify(categoryRepository, never()).save(any());
    }

    @Test
    void update_duplicateAmongActive_returns400() {
        when(categoryRepository.findByIdAndDeletedDateIsNull(5L)).thenReturn(Optional.of(category(5L, "Старое", 2L)));
        when(categoryRepository.existsByNameAndParentIdAndDeletedDateIsNullAndIdNot("Продажи", 2L, 5L)).thenReturn(true);

        assertThatThrownBy(() -> service.update(5L, updateName("Продажи"), 1L))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Категория с названием 'Продажи' уже существует на этом уровне");
        verify(categoryRepository, never()).save(any());
    }

    @Test
    void update_sameNameAsDeleted_allowsRename() {
        CJCategory category = category(5L, "Старое", null);
        when(categoryRepository.findByIdAndDeletedDateIsNull(5L)).thenReturn(Optional.of(category));
        when(categoryRepository.existsByNameAndParentIdIsNullAndDeletedDateIsNullAndIdNot("Продажи", 5L)).thenReturn(false);

        service.update(5L, updateName("Продажи"), 3L);

        assertThat(category.getName()).isEqualTo("Продажи");
        assertThat(category.getOwnerId()).isEqualTo(3L);
        verify(categoryRepository).save(category);
    }

    @Test
    void update_blankName_returns400() {
        when(categoryRepository.findByIdAndDeletedDateIsNull(5L)).thenReturn(Optional.of(category(5L, "Старое", 2L)));

        assertThatThrownBy(() -> service.update(5L, updateName("  "), 1L))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Название категории не передано");
        verify(categoryRepository, never()).save(any());
    }

    @Test
    void update_emptyBody_returns400() {
        assertThatThrownBy(() -> service.update(5L, new CjCategoryUpdateRequestDto(), 1L))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Тело запроса не передано");
        verify(categoryRepository, never()).save(any());
    }

    @Test
    void delete_softDeletesCategory() {
        CJCategory category = category(5L, "Продажи", null);
        when(categoryRepository.findByIdAndDeletedDateIsNull(5L)).thenReturn(Optional.of(category));
        when(categoryRepository.findByParentIdAndDeletedDateIsNullOrderByIdAsc(5L)).thenReturn(List.of());
        when(relationRepository.findCjIdsByCategoryId(5L)).thenReturn(List.of());

        service.delete(5L);

        assertThat(category.getDeletedDate()).isNotNull();
        verify(categoryRepository).save(category);
        verify(categoryRepository, never()).deleteById(any());
    }

    @Test
    void delete_missingOrAlreadyDeleted_returns404() {
        when(categoryRepository.findByIdAndDeletedDateIsNull(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(9L))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Категория с id = 9 не найдена");
        verify(categoryRepository, never()).save(any());
        verify(categoryRepository, never()).deleteById(any());
    }

    @Test
    void delete_withActiveChildren_returns400() {
        when(categoryRepository.findByIdAndDeletedDateIsNull(5L)).thenReturn(Optional.of(category(5L, "Продажи", null)));
        when(categoryRepository.findByParentIdAndDeletedDateIsNullOrderByIdAsc(5L)).thenReturn(List.of(
                category(6L, "Онбординг", 5L),
                category(7L, "Оплата", 5L)
        ));

        assertThatThrownBy(() -> service.delete(5L))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Категория используется: есть дочерние категории (Онбординг, Оплата)");
        verify(categoryRepository, never()).save(any());
        verify(relationRepository, never()).findCjIdsByCategoryId(any());
    }

    @Test
    void delete_withOnlySoftDeletedChildren_allowsDelete() {
        CJCategory category = category(5L, "Продажи", null);
        when(categoryRepository.findByIdAndDeletedDateIsNull(5L)).thenReturn(Optional.of(category));
        when(categoryRepository.findByParentIdAndDeletedDateIsNullOrderByIdAsc(5L)).thenReturn(List.of());
        when(relationRepository.findCjIdsByCategoryId(5L)).thenReturn(List.of());

        service.delete(5L);

        assertThat(category.getDeletedDate()).isNotNull();
        verify(categoryRepository).save(category);
    }

    @Test
    void delete_withLinkedCj_returns400() {
        when(categoryRepository.findByIdAndDeletedDateIsNull(5L)).thenReturn(Optional.of(category(5L, "Продажи", null)));
        when(categoryRepository.findByParentIdAndDeletedDateIsNullOrderByIdAsc(5L)).thenReturn(List.of());
        when(relationRepository.findCjIdsByCategoryId(5L)).thenReturn(List.of(10L, 12L));

        assertThatThrownBy(() -> service.delete(5L))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Категория используется: есть привязанные CJ (10, 12)");
        verify(categoryRepository, never()).save(any());
        verify(categoryRepository, never()).deleteById(any());
    }

    private static CJCategory category(Long id, String name, Long parentId) {
        CJCategory category = new CJCategory();
        category.setId(id);
        category.setName(name);
        category.setParentId(parentId);
        return category;
    }

    private static CjCategoryUpdateRequestDto updateName(String name) {
        CjCategoryUpdateRequestDto body = new CjCategoryUpdateRequestDto();
        body.setName(name);
        return body;
    }

    private static CjCategoryCreateRequestDto request(String name, Long parentId) {
        CjCategoryCreateRequestDto body = new CjCategoryCreateRequestDto();
        body.setName(name);
        body.setParentId(parentId);
        return body;
    }
}
