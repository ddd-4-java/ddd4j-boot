package io.ddd4j.boot.sample.demo.adapter.web;

import io.ddd4j.boot.sample.demo.app.command.CreateDemoCommand;
import io.ddd4j.boot.sample.demo.app.command.UpdateDemoCommand;
import io.ddd4j.boot.sample.demo.app.dto.DemoDTO;
import io.ddd4j.boot.sample.demo.app.service.DemoApplicationService;
import io.ddd4j.core.api.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Demo REST接口
 */
@Tag(name = "Demo管理", description = "Demo相关的API接口")
@RestController
@RequestMapping("/api/demos")

public class DemoController {

    private final DemoApplicationService demoApplicationService;

    /**
     * 创建业务接口。
     * @param demoApplicationService 示例应用服务
     */
    public DemoController(DemoApplicationService demoApplicationService) {
        this.demoApplicationService = demoApplicationService;
    }

    /**
     * 创建Demo
     *
     * @param command 用例命令
     * @return 新增示例记录的结果
     */
    @Operation(summary = "创建Demo", description = "创建新的Demo记录")
    @PostMapping
    public R<DemoDTO> createDemo(@Valid @RequestBody CreateDemoCommand command) {
        DemoDTO demo = demoApplicationService.createDemo(command);
        return R.success(demo);
    }

    /**
     * 更新Demo
     *
     * @param id 实体标识
     * @param command 用例命令
     * @return 修改示例记录的结果
     */
    @Operation(summary = "更新Demo", description = "更新指定Demo的信息")
    @PutMapping("/{id}")
    public R<DemoDTO> updateDemo(
            @Parameter(description = "Demo ID", example = "1", required = true)
            @PathVariable Long id,
            @Valid @RequestBody UpdateDemoCommand command) {
        command.setId(id);
        DemoDTO demo = demoApplicationService.updateDemo(command);
        return R.success(demo);
    }

    /**
     * 根据ID查询Demo
     *
     * @param id 实体标识
     * @return 指定标识的示例数据
     */
    @Operation(summary = "根据ID查询Demo", description = "根据Demo ID查询详细信息")
    @GetMapping("/{id}")
    public R<DemoDTO> getDemoById(
            @Parameter(description = "Demo ID", example = "1", required = true)
            @PathVariable Long id) {
        DemoDTO demo = demoApplicationService.getDemoById(id);
        return R.success(demo);
    }

    /**
     * 查询所有Demo
     *
     * @return 全部示例数据
     */
    @Operation(summary = "查询所有Demo", description = "查询所有Demo记录列表")
    @GetMapping
    public R<List<DemoDTO>> getAllDemos() {
        List<DemoDTO> demos = demoApplicationService.getAllDemos();
        return R.success(demos);
    }

    /**
     * 删除Demo
     *
     * @param id 实体标识
     * @return 删除指定记录的结果
     */
    @Operation(summary = "删除Demo", description = "根据ID删除指定Demo")
    @DeleteMapping("/{id}")
    public R<String> deleteDemo(
            @Parameter(description = "Demo ID", example = "1", required = true)
            @PathVariable Long id) {
        demoApplicationService.deleteDemo(id);
        return R.success("删除成功");
    }

    /**
     * 批量删除Demo
     *
     * @param ids 实体标识集合
     * @return 批量删除结果
     */
    @Operation(summary = "批量删除Demo", description = "根据ID列表批量删除Demo")
    @DeleteMapping("/batch")
    public R<String> deleteDemos(
            @Parameter(description = "Demo ID列表", required = true)
            @RequestBody List<Long> ids) {
        demoApplicationService.deleteDemos(ids);
        return R.success("批量删除成功");
    }
}
