package io.ddd4j.boot.sample.layered.interfaces;

import io.ddd4j.boot.sample.layered.domain.model.User;
import io.ddd4j.boot.sample.layered.domain.model.UserQuery;
import io.ddd4j.core.api.R;
import io.ddd4j.core.api.Page;
import org.springframework.web.bind.annotation.*;

/**
 * 用户接口层。
 *
 * <p>直接调用领域层的充血方法（user.save() / user.rename()），
 * 演示"Controller → 领域模型"的简洁调用链，无需 Service 层中转。
 *
 * @author wandl
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    /**
     * 注册用户（充血 save）。
     *
     * @param req 手机号与初始昵称
     * @return 已分配标识的新用户
     */
    @PostMapping
    public R<User> register(@RequestBody RegisterRequest req) {
        // 充血模型：直接 new + save，无需 Service 层
        User user = new User(req.getPhone(), req.getNickname());
        user.save();
        return R.success(user);
    }

    /**
     * 修改昵称（充血 rename + update）。
     *
     * @param id 用户标识
     * @param req 新昵称
     * @return 修改后的用户
     */
    @PostMapping("/{id}/rename")
    public R<User> rename(@PathVariable String id, @RequestBody RenameRequest req) {
        // 充血查询：new UserQuery().setId(id).one("用户不存在")
        User user = (User) new UserQuery().setId(id).one("用户不存在");
        user.rename(req.getNickname());
        user.update();
        return R.success(user);
    }

    /**
     * 禁用用户（充血 disable + update）。
     *
     * @param id 用户标识
     * @return 已禁用的用户
     */
    @PostMapping("/{id}/disable")
    public R<User> disable(@PathVariable String id) {
        User user = (User) new UserQuery().setId(id).one("用户不存在");
        user.disable();
        user.update();
        return R.success(user);
    }

    /**
     * 按手机号查询（充血查询 one）。
     *
     * @param phone 用户手机号
     * @return 与手机号匹配的用户
     */
    @GetMapping("/phone/{phone}")
    public R<User> getByPhone(@PathVariable String phone) {
        User user = (User) new UserQuery().setPhone(phone).one("用户不存在");
        return R.success(user);
    }

    /**
     * 分页查询（充血查询 page）。
     *
     * @param query 用户筛选条件和分页参数
     * @return 符合筛选条件的用户页
     */
    @GetMapping
    public R<Page<User>> page(UserQuery query) {
        Page<User> page = query.page();
        return R.success(page);
    }

    /**
     * 按手机号检查是否已注册（充血断言 notExist）。
     *
     * @param phone 待注册的手机号
     * @return 手机号可用时的提示
     */
    @GetMapping("/phone/{phone}/check")
    public R<String> checkPhone(@PathVariable String phone) {
        // notExist: 查到就抛异常（该手机号已注册），查不到才通过
        new UserQuery().setPhone(phone).notExist("该手机号已注册");
        return R.success("手机号可用");
    }

    // === 请求 DTO ===

    /** 注册用户时提交的手机号与昵称。 */
    public static class RegisterRequest {
        private String phone;
        private String nickname;

        /**
         * 读取用户手机号。
         *
         * @return 用户手机号
         */
        public String getPhone() {
            return phone;
        }

        /**
         * 设置用户手机号。
         *
         * @param phone 用户手机号
         */
        public void setPhone(String phone) {
            this.phone = phone;
        }

        /**
         * 读取用户昵称。
         *
         * @return 用户昵称
         */
        public String getNickname() {
            return nickname;
        }

        /**
         * 设置用户昵称。
         *
         * @param nickname 用户昵称
         */
        public void setNickname(String nickname) {
            this.nickname = nickname;
        }
    }

    /** 修改现有用户昵称的请求。 */
    public static class RenameRequest {
        private String nickname;

        /**
         * 读取用户昵称。
         *
         * @return 用户昵称
         */
        public String getNickname() {
            return nickname;
        }

        /**
         * 设置用户昵称。
         *
         * @param nickname 用户昵称
         */
        public void setNickname(String nickname) {
            this.nickname = nickname;
        }
    }

}
