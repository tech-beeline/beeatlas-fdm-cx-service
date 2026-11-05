package ru.beeline.cxbackend.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.beeline.cxbackend.domain.cj.CJCategory;
import ru.beeline.cxbackend.dto.CjCategoryCreateRequestDto;
import ru.beeline.cxbackend.exception.BadRequestException;
import ru.beeline.cxbackend.exception.ForbiddenException;
import ru.beeline.cxbackend.exception.NotFoundException;
import ru.beeline.cxbackend.repository.CJCategoryRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CJCategoryServiceTest {

    private static final String USER_ID = "15";
    private static final String PERMISSIONS = "CREATE_ARTIFACT";
    private static final String PRODUCTS = "1,2";

    @Mock
    private CJCategoryRepository categoryRepository;

    @InjectMocks
    private CJCategoryService service;

    @Test
    void create_rootCategory() {
        when(categoryRepository.existsByNameAndParentIdIsNull("Продажи")).thenReturn(false);
        when(categoryRepository.save(any())).thenAnswer(invocation -> {
            CJCategory category = invocation.getArgument(0);
            category.setId(7L);
            return category;
        });

        Long id = service.create(USER_ID, "CX_ADMINISTRATOR", PERMISSIONS, PRODUCTS, request("Продажи", null));

        assertThat(id).isEqualTo(7L);
        ArgumentCaptor<CJCategory> captor = ArgumentCaptor.forClass(CJCategory.class);
        verify(categoryRepository).save(captor.capture());
        assertThat(captor.getValue().getName()).isEqualTo("Продажи");
        assertThat(captor.getValue().getParentId()).isNull();
    }

    @Test
    void create_childCategory() {
        when(categoryRepository.existsById(3L)).thenReturn(true);
        when(categoryRepository.existsByNameAndParentId("Оплата", 3L)).thenReturn(false);
        when(categoryRepository.save(any())).thenAnswer(invocation -> {
            CJCategory category = invocation.getArgument(0);
            category.setId(8L);
            return category;
        });

        Long id = service.create(USER_ID, "PRODUCT_OWNER,ADMINISTRATOR", PERMISSIONS, PRODUCTS, request("  Оплата  ", 3L));

        assertThat(id).isEqualTo(8L);
        ArgumentCaptor<CJCategory> captor = ArgumentCaptor.forClass(CJCategory.class);
        verify(categoryRepository).save(captor.capture());
        assertThat(captor.getValue().getName()).isEqualTo("Оплата");
        assertThat(captor.getValue().getParentId()).isEqualTo(3L);
    }

    @Test
    void create_blankName_returns400() {
        assertThatThrownBy(() -> service.create(USER_ID, "CX_ADMINISTRATOR", PERMISSIONS, PRODUCTS, request("  ", null)))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Название категории не передано");
        verify(categoryRepository, never()).save(any());
    }

    @Test
    void create_missingParent_returns404() {
        when(categoryRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> service.create(USER_ID, "CX_ADMINISTRATOR", PERMISSIONS, PRODUCTS, request("Новая", 99L)))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Родительская категория с id = 99 не найдена");
        verify(categoryRepository, never()).save(any());
    }

    @Test
    void create_duplicateOnSameLevel_returns400() {
        when(categoryRepository.existsByNameAndParentIdIsNull("Продажи")).thenReturn(true);

        assertThatThrownBy(() -> service.create(USER_ID, "ADMINISTRATOR", PERMISSIONS, PRODUCTS, request("Продажи", null)))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Категория с названием 'Продажи' уже существует на этом уровне");
        verify(categoryRepository, never()).save(any());
    }

    @Test
    void create_withoutAdminRole_returns403() {
        assertThatThrownBy(() -> service.create(USER_ID, "PRODUCT_OWNER", PERMISSIONS, PRODUCTS, request("Продажи", null)))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage(CxAdministratorAccess.FORBIDDEN_MESSAGE);
        verify(categoryRepository, never()).save(any());
    }

    @Test
    void create_missingAuthHeader_returns403() {
        assertThatThrownBy(() -> service.create(null, "CX_ADMINISTRATOR", PERMISSIONS, PRODUCTS, request("Продажи", null)))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage(CxAdministratorAccess.FORBIDDEN_MESSAGE);
        verify(categoryRepository, never()).save(any());
    }

    private static CjCategoryCreateRequestDto request(String name, Long parentId) {
        CjCategoryCreateRequestDto body = new CjCategoryCreateRequestDto();
        body.setName(name);
        body.setParentId(parentId);
        return body;
    }
}
