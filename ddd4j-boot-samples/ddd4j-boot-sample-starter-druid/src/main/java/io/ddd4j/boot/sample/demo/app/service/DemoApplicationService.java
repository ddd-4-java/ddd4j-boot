package io.ddd4j.boot.sample.demo.app.service;

import lombok.extern.slf4j.Slf4j;
import io.ddd4j.boot.sample.demo.app.command.CreateDemoCommand;
import io.ddd4j.boot.sample.demo.app.command.UpdateDemoCommand;
import io.ddd4j.boot.sample.demo.app.dto.DemoDTO;
import io.ddd4j.boot.sample.demo.domain.model.entity.DemoEntity;
import io.ddd4j.boot.sample.demo.domain.repository.DemoRepository;
import io.ddd4j.core.exception.BizRuntimeException;


import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Demo应用服务
 */

@Service

@Slf4j
public class DemoApplicationService {

    private final DemoRepository demoRepository;

    /**
     * 创建示例应用服务。
     * @param demoRepository 示例仓储
     */
    public DemoApplicationService(DemoRepository demoRepository) {
        this.demoRepository = demoRepository;
    }

    /**
     * 创建Demo
     *
     * @param command 用例命令
     * @return 新增示例记录的结果
     */
    @Transactional(rollbackFor = Exception.class)
    public DemoDTO createDemo(CreateDemoCommand command) {
        log.info("创建Demo，名称: {}", command.getName());

        DemoEntity entity = new DemoEntity();
        entity.setName(command.getName());
        entity.setIntro(command.getIntro());
        entity.setOrderBy(command.getOrderBy());
        entity.setStatus(command.getStatus() != null ? command.getStatus() : 1);

        DemoEntity saved = demoRepository.save(entity);
        return toDTO(saved);
    }

    /**
     * 更新Demo
     *
     * @param command 用例命令
     * @return 修改示例记录的结果
     */
    @Transactional(rollbackFor = Exception.class)
    public DemoDTO updateDemo(UpdateDemoCommand command) {
        log.info("更新Demo，ID: {}", command.getId());

        DemoEntity entity = demoRepository.findById(command.getId())
                .orElseThrow(() -> new BizRuntimeException("Demo不存在"));

        if (command.getName() != null) {
            entity.setName(command.getName());
        }
        if (command.getIntro() != null) {
            entity.setIntro(command.getIntro());
        }
        if (command.getOrderBy() != null) {
            entity.setOrderBy(command.getOrderBy());
        }
        if (command.getStatus() != null) {
            entity.setStatus(command.getStatus());
        }

        DemoEntity saved = demoRepository.save(entity);
        return toDTO(saved);
    }

    /**
     * 根据ID查询Demo
     *
     * @param id 实体标识
     * @return 指定标识的示例数据
     */
    public DemoDTO getDemoById(Long id) {
        return demoRepository.findById(id)
                .map(this::toDTO)
                .orElseThrow(() -> new BizRuntimeException("Demo不存在"));
    }

    /**
     * 查询所有Demo
     *
     * @return 全部示例数据
     */
    public List<DemoDTO> getAllDemos() {
        return demoRepository.findAll().stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    /**
     * 删除Demo
     *
     * @param id 实体标识
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteDemo(Long id) {
        log.info("删除Demo，ID: {}", id);
        demoRepository.delete(id);
    }

    /**
     * 批量删除Demo
     *
     * @param ids 实体标识集合
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteDemos(List<Long> ids) {
        log.info("批量删除Demo，IDs: {}", ids);
        ids.forEach(this::deleteDemo);
    }

    /**
     * 实体转DTO
     */
    private DemoDTO toDTO(DemoEntity entity) {
        DemoDTO dto = new DemoDTO();
        dto.setId(entity.getId());
        dto.setName(entity.getName());
        dto.setIntro(entity.getIntro());
        dto.setOrderBy(entity.getOrderBy());
        dto.setStatus(entity.getStatus());
        dto.setCreateTime(entity.getCreateTime());
        dto.setUpdateTime(entity.getUpdateTime());
        return dto;
    }
}
