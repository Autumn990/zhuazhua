package com.zhuazhua.module.pet.service;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhuazhua.common.BizException;
import com.zhuazhua.common.ErrorCode;
import com.zhuazhua.common.PageResult;
import com.zhuazhua.module.pet.dto.PetSubmissionForm;
import com.zhuazhua.module.pet.dto.PetSubmissionVO;
import com.zhuazhua.module.pet.entity.Pet;
import com.zhuazhua.module.pet.entity.PetSubmission;
import com.zhuazhua.module.pet.mapper.PetMapper;
import com.zhuazhua.module.pet.mapper.PetSubmissionMapper;
import com.zhuazhua.module.shelter.entity.Shelter;
import com.zhuazhua.module.shelter.mapper.ShelterMapper;
import com.zhuazhua.module.user.entity.User;
import com.zhuazhua.module.user.mapper.UserMapper;
import com.zhuazhua.module.user.service.MessageService;
import com.zhuazhua.security.UserHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 用户送养申请：提交 → 管理员审核 → 通过后生成正式宠物档案 / 驳回可修改重提。
 * 状态：0待审核 1已通过 2已驳回 3已撤回。
 */
@Service
public class PetSubmissionService {
    private static final Set<String> SPECIES = Set.of("猫", "狗", "其他");
    private static final Set<String> SIZES = Set.of("小", "中", "大");
    private static final int MAX_IMAGES = 6;

    @Resource
    private PetSubmissionMapper submissionMapper;
    @Resource
    private PetMapper petMapper;
    @Resource
    private UserMapper userMapper;
    @Resource
    private ShelterMapper shelterMapper;
    @Resource
    private MessageService messageService;

    // ---------------- 用户端 ----------------

    @Transactional(rollbackFor = Exception.class)
    public Long submit(Long uid, PetSubmissionForm form) {
        User user = userMapper.selectById(uid);
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        PetSubmission s = normalize(form);
        s.setUserId(uid);
        if (!StringUtils.hasText(s.getCity())) {
            s.setCity(trim(user.getCity()));
        }
        s.setShelterId(resolveShelterId(s.getCity(), form.getShelterId()));
        s.setStatus(PetSubmission.STATUS_PENDING);
        submissionMapper.insert(s);
        messageService.send(uid, "ADOPTION", "送养申请已提交",
                "您发布的「" + s.getName() + "」已提交，管理员审核通过后将公开展示", s.getId());
        return s.getId();
    }

    public PageResult<PetSubmissionVO> mine(Long uid, Integer status, int page, int size) {
        int p = Math.max(page, 1);
        int s = Math.min(Math.max(size, 1), 50);
        Page<PetSubmission> res = submissionMapper.selectPage(new Page<>(p, s),
                new LambdaQueryWrapper<PetSubmission>()
                        .eq(PetSubmission::getUserId, uid)
                        .eq(status != null, PetSubmission::getStatus, status)
                        .orderByDesc(PetSubmission::getCreateTime).orderByDesc(PetSubmission::getId));
        return new PageResult<>(res.getTotal(), toVOs(res.getRecords(), false));
    }

    public PetSubmissionVO detailForUser(Long id, Long uid) {
        return toVOs(List.of(getOwned(id, uid)), false).get(0);
    }

    /** 修改：仅待审核/已驳回可改；已驳回修改后自动重新进入待审核，并允许按新城市/站点改派归属救助站。 */
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, Long uid, PetSubmissionForm form) {
        PetSubmission old = getOwned(id, uid);
        if (old.getStatus() != PetSubmission.STATUS_PENDING && old.getStatus() != PetSubmission.STATUS_REJECTED) {
            throw new BizException(ErrorCode.CONFLICT, "仅待审核或已驳回的申请可修改");
        }
        PetSubmission n = normalize(form);
        if (!StringUtils.hasText(n.getCity())) {
            n.setCity(old.getCity());
        }
        boolean allowReassign = old.getShelterId() == null || old.getStatus() == PetSubmission.STATUS_REJECTED;
        Long nextShelterId = allowReassign ? resolveShelterId(n.getCity(), form.getShelterId()) : old.getShelterId();
        int rows = submissionMapper.update(null, new LambdaUpdateWrapper<PetSubmission>()
                .eq(PetSubmission::getId, id).eq(PetSubmission::getUserId, uid)
                .in(PetSubmission::getStatus, PetSubmission.STATUS_PENDING, PetSubmission.STATUS_REJECTED)
                .set(PetSubmission::getCity, n.getCity())
                .set(allowReassign, PetSubmission::getShelterId, nextShelterId)
                .set(PetSubmission::getName, n.getName())
                .set(PetSubmission::getSpecies, n.getSpecies())
                .set(PetSubmission::getBreed, n.getBreed())
                .set(PetSubmission::getGender, n.getGender())
                .set(PetSubmission::getAgeMonth, n.getAgeMonth())
                .set(PetSubmission::getSize, n.getSize())
                .set(PetSubmission::getVaccinated, n.getVaccinated())
                .set(PetSubmission::getNeutered, n.getNeutered())
                .set(PetSubmission::getDewormed, n.getDewormed())
                .set(PetSubmission::getHealth, n.getHealth())
                .set(PetSubmission::getPersonality, n.getPersonality())
                .set(PetSubmission::getStory, n.getStory())
                .set(PetSubmission::getCover, n.getCover())
                .set(PetSubmission::getImagesJson, n.getImagesJson())
                .set(PetSubmission::getStatus, PetSubmission.STATUS_PENDING)
                .set(PetSubmission::getRejectReason, null)
                .set(PetSubmission::getReviewerId, null)
                .set(PetSubmission::getReviewTime, null));
        if (rows == 0) {
            throw new BizException(ErrorCode.CONFLICT, "申请状态已变化，请刷新后重试");
        }
        messageService.send(uid, "ADOPTION", "送养申请已重新提交",
                "您修改了「" + n.getName() + "」的送养信息，已重新提交等待管理员审核", id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void withdraw(Long id, Long uid) {
        PetSubmission old = getOwned(id, uid);
        if (old.getStatus() != PetSubmission.STATUS_PENDING) {
            throw new BizException(ErrorCode.CONFLICT, "仅待审核的申请可撤回");
        }
        int rows = submissionMapper.update(null, new LambdaUpdateWrapper<PetSubmission>()
                .eq(PetSubmission::getId, id).eq(PetSubmission::getUserId, uid)
                .eq(PetSubmission::getStatus, PetSubmission.STATUS_PENDING)
                .set(PetSubmission::getStatus, PetSubmission.STATUS_WITHDRAWN));
        if (rows == 0) {
            throw new BizException(ErrorCode.CONFLICT, "申请状态已变化，请刷新后重试");
        }
        messageService.send(uid, "ADOPTION", "送养申请已撤回",
                "您已撤回「" + old.getName() + "」的送养申请", id);
    }

    public void delete(Long id, Long uid) {
        PetSubmission old = getOwned(id, uid);
        if (old.getStatus() != PetSubmission.STATUS_REJECTED && old.getStatus() != PetSubmission.STATUS_WITHDRAWN) {
            throw new BizException(ErrorCode.CONFLICT, "仅已驳回或已撤回的申请可删除");
        }
        int rows = submissionMapper.delete(new LambdaQueryWrapper<PetSubmission>()
                .eq(PetSubmission::getId, id)
                .eq(PetSubmission::getUserId, uid)
                .in(PetSubmission::getStatus, PetSubmission.STATUS_REJECTED, PetSubmission.STATUS_WITHDRAWN));
        if (rows == 0) {
            throw new BizException(ErrorCode.CONFLICT, "申请状态已变化，请刷新后重试");
        }
    }

    // ---------------- 管理端 ----------------

    public PageResult<PetSubmissionVO> adminPage(Integer status, String keyword, String species, int page, int size) {
        int p = Math.max(page, 1);
        int s = Math.min(Math.max(size, 1), 50);
        Page<PetSubmission> res = submissionMapper.selectPage(new Page<>(p, s),
                new LambdaQueryWrapper<PetSubmission>()
                        .eq(PetSubmission::getShelterId, UserHolder.requireShelterId())
                        .eq(status != null, PetSubmission::getStatus, status)
                        .like(StringUtils.hasText(keyword), PetSubmission::getName, trim(keyword))
                        .eq(StringUtils.hasText(species), PetSubmission::getSpecies, trim(species))
                        .orderByAsc(PetSubmission::getStatus)
                        .orderByDesc(PetSubmission::getCreateTime).orderByDesc(PetSubmission::getId));
        return new PageResult<>(res.getTotal(), toVOs(res.getRecords(), true));
    }

    public PetSubmissionVO adminDetail(Long id) {
        PetSubmission s = getForShelter(id);
        return toVOs(List.of(s), true).get(0);
    }

    public long pendingCount() {
        return submissionMapper.selectCount(new LambdaQueryWrapper<PetSubmission>()
                .eq(PetSubmission::getShelterId, UserHolder.requireShelterId())
                .eq(PetSubmission::getStatus, PetSubmission.STATUS_PENDING));
    }

    /** 通过：生成正式宠物档案（归属选定救助站、个人送养来源），并回填 petId。 */
    @Transactional(rollbackFor = Exception.class)
    public Long approve(Long id, Long reviewerId, Long shelterId) {
        Long currentShelterId = UserHolder.requireShelterId();
        if (shelterId != null && !currentShelterId.equals(shelterId)) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        shelterId = currentShelterId;
        Shelter shelter = shelterMapper.selectById(shelterId);
        if (shelter == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "归属救助站不存在");
        }
        PetSubmission s = getForShelter(id);
        int rows = submissionMapper.update(null, new LambdaUpdateWrapper<PetSubmission>()
                .eq(PetSubmission::getId, id)
                .eq(PetSubmission::getShelterId, UserHolder.requireShelterId())
                .eq(PetSubmission::getStatus, PetSubmission.STATUS_PENDING)
                .set(PetSubmission::getStatus, PetSubmission.STATUS_APPROVED)
                .set(PetSubmission::getReviewerId, reviewerId)
                .set(PetSubmission::getReviewTime, LocalDateTime.now())
                .set(PetSubmission::getShelterId, shelterId)
                .set(PetSubmission::getRejectReason, null));
        if (rows == 0) {
            throw new BizException(ErrorCode.CONFLICT, "该申请已被审核，请刷新后重试");
        }
        Pet pet = new Pet();
        pet.setShelterId(shelterId);
        pet.setName(s.getName());
        pet.setSpecies(s.getSpecies());
        pet.setBreed(s.getBreed());
        pet.setGender(s.getGender());
        pet.setAgeMonth(s.getAgeMonth());
        pet.setSize(s.getSize());
        pet.setVaccinated(s.getVaccinated());
        pet.setNeutered(s.getNeutered());
        pet.setDewormed(s.getDewormed());
        pet.setHealth(s.getHealth());
        pet.setPersonality(s.getPersonality());
        pet.setStory(s.getStory());
        pet.setCover(s.getCover());
        pet.setImagesJson(s.getImagesJson());
        pet.setStatus(0);
        pet.setSource(1);
        pet.setOwnerUserId(s.getUserId());
        petMapper.insert(pet);
        submissionMapper.update(null, new LambdaUpdateWrapper<PetSubmission>()
                .eq(PetSubmission::getId, id)
                .set(PetSubmission::getPetId, pet.getId()));
        messageService.send(s.getUserId(), "ADOPTION", "送养申请审核通过",
                "您发布的「" + s.getName() + "」已通过审核并成功发布，感谢您的爱心", pet.getId());
        return pet.getId();
    }

    /** 驳回：必须填写原因，站内信通知发布人，可修改后重新提交。 */
    @Transactional(rollbackFor = Exception.class)
    public void reject(Long id, Long reviewerId, String reason) {
        String r = trim(reason);
        if (r.isEmpty()) {
            throw new BizException("请填写驳回原因");
        }
        if (r.length() > 200) {
            throw new BizException("驳回原因最多 200 个字");
        }
        PetSubmission s = getForShelter(id);
        int rows = submissionMapper.update(null, new LambdaUpdateWrapper<PetSubmission>()
                .eq(PetSubmission::getId, id)
                .eq(PetSubmission::getShelterId, UserHolder.requireShelterId())
                .eq(PetSubmission::getStatus, PetSubmission.STATUS_PENDING)
                .set(PetSubmission::getShelterId, UserHolder.requireShelterId())
                .set(PetSubmission::getStatus, PetSubmission.STATUS_REJECTED)
                .set(PetSubmission::getRejectReason, r)
                .set(PetSubmission::getReviewerId, reviewerId)
                .set(PetSubmission::getReviewTime, LocalDateTime.now()));
        if (rows == 0) {
            throw new BizException(ErrorCode.CONFLICT, "该申请已被审核，请刷新后重试");
        }
        messageService.send(s.getUserId(), "ADOPTION", "送养申请未通过审核",
                "您发布的「" + s.getName() + "」未通过审核，原因：" + r + "。您可以修改后重新提交", id);
    }

    // ---------------- 内部工具 ----------------

    private PetSubmission getForShelter(Long id) {
        PetSubmission submission = submissionMapper.selectOne(new LambdaQueryWrapper<PetSubmission>()
                .eq(PetSubmission::getId, id)
                .eq(PetSubmission::getShelterId, UserHolder.requireShelterId()));
        if (submission == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "送养申请不存在");
        }
        return submission;
    }

    private Long resolveShelterId(String city, Long requestedShelterId) {
        if (requestedShelterId != null) {
            if (shelterMapper.selectById(requestedShelterId) == null) {
                throw new BizException(ErrorCode.NOT_FOUND, "救助站不存在");
            }
            return requestedShelterId;
        }
        String normalizedCity = com.zhuazhua.common.CityUtils.normalize(city);
        List<Shelter> shelters = shelterMapper.selectList(new LambdaQueryWrapper<Shelter>().orderByAsc(Shelter::getId));
        for (Shelter shelter : shelters) {
            if (StringUtils.hasText(normalizedCity)
                    && normalizedCity.equals(com.zhuazhua.common.CityUtils.cityOfAddress(shelter.getAddress()))) {
                return shelter.getId();
            }
        }
        if (shelters.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND, "暂无可用救助站");
        }
        return shelters.get(0).getId();
    }

    private PetSubmission getOwned(Long id, Long uid) {
        PetSubmission s = submissionMapper.selectById(id);
        if (s == null || !s.getUserId().equals(uid)) {
            throw new BizException(ErrorCode.NOT_FOUND, "送养申请不存在");
        }
        return s;
    }

    private PetSubmission normalize(PetSubmissionForm f) {
        if (f == null) {
            throw new BizException("请填写送养信息");
        }
        String name = trim(f.getName());
        if (name.isEmpty()) {
            throw new BizException("请填写宠物昵称");
        }
        if (name.length() > 32) {
            throw new BizException("宠物昵称最多 32 个字");
        }
        String species = trim(f.getSpecies());
        if (!SPECIES.contains(species)) {
            throw new BizException("请选择宠物物种（猫/狗/其他）");
        }
        String breed = trim(f.getBreed());
        if (breed.length() > 32) {
            throw new BizException("品种最多 32 个字");
        }
        Integer gender = f.getGender() == null ? 0 : f.getGender();
        if (gender < 0 || gender > 2) {
            throw new BizException("性别参数不正确");
        }
        Integer ageMonth = f.getAgeMonth();
        if (ageMonth != null && (ageMonth < 0 || ageMonth > 360)) {
            throw new BizException("月龄需在 0–360 之间");
        }
        String size = trim(f.getSize());
        if (!size.isEmpty() && !SIZES.contains(size)) {
            throw new BizException("体型只能是 小/中/大");
        }
        String health = trim(f.getHealth());
        if (health.length() > 200) {
            throw new BizException("健康描述最多 200 个字");
        }
        String personality = trim(f.getPersonality());
        if (personality.length() > 200) {
            throw new BizException("性格特点最多 200 个字");
        }
        String story = trim(f.getStory());
        if (story.length() > 2000) {
            throw new BizException("救助故事最多 2000 个字");
        }
        String city = trim(f.getCity());
        if (city.length() > 32) {
            throw new BizException("城市名称最多 32 个字");
        }
        List<String> imgs = new ArrayList<>();
        if (f.getImages() != null) {
            for (String u : f.getImages()) {
                String img = trim(u);
                if (!img.isEmpty()) {
                    if (img.length() > 255) {
                        throw new BizException("图片地址过长");
                    }
                    if (!img.startsWith("/files/") && !img.startsWith("/static/")) {
                        throw new BizException("图片地址非法，请通过上传接口上传");
                    }
                    imgs.add(img);
                }
            }
        }
        if (imgs.size() > MAX_IMAGES) {
            throw new BizException("最多上传 " + MAX_IMAGES + " 张图片");
        }
        String cover = trim(f.getCover());
        if (cover.isEmpty() && !imgs.isEmpty()) {
            cover = imgs.get(0);
        }
        if (cover.length() > 255) {
            throw new BizException("封面地址过长");
        }
        if (!cover.isEmpty() && !cover.startsWith("/files/") && !cover.startsWith("/static/")) {
            throw new BizException("封面地址非法，请通过上传接口上传");
        }

        PetSubmission s = new PetSubmission();
        s.setCity(city);
        s.setName(name);
        s.setSpecies(species);
        s.setBreed(breed);
        s.setGender(gender);
        s.setAgeMonth(ageMonth);
        s.setSize(size);
        s.setVaccinated(f.getVaccinated() == null ? 0 : (f.getVaccinated() != 0 ? 1 : 0));
        s.setNeutered(f.getNeutered() == null ? 0 : (f.getNeutered() != 0 ? 1 : 0));
        s.setDewormed(f.getDewormed() == null ? 0 : (f.getDewormed() != 0 ? 1 : 0));
        s.setHealth(health);
        s.setPersonality(personality);
        s.setStory(story);
        s.setCover(cover);
        s.setImagesJson(imgs.isEmpty() ? null : JSONUtil.toJsonStr(imgs));
        return s;
    }

    private List<PetSubmissionVO> toVOs(List<PetSubmission> list, boolean forAdmin) {
        if (list == null || list.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> userIds = list.stream().map(PetSubmission::getUserId).filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        list.stream().map(PetSubmission::getReviewerId).filter(java.util.Objects::nonNull).forEach(userIds::add);
        Map<Long, User> users = userIds.isEmpty() ? Collections.emptyMap()
                : userMapper.selectBatchIds(userIds).stream().collect(Collectors.toMap(User::getId, Function.identity()));
        List<Shelter> shelters = shelterMapper.selectList(new LambdaQueryWrapper<Shelter>().orderByAsc(Shelter::getId));
        Map<Long, Shelter> shelterMap = shelters.stream().collect(Collectors.toMap(Shelter::getId, Function.identity()));
        List<PetSubmissionVO> vos = new ArrayList<>();
        for (PetSubmission s : list) {
            PetSubmissionVO v = new PetSubmissionVO();
            v.setId(s.getId());
            v.setUserId(s.getUserId());
            User pub = users.get(s.getUserId());
            if (pub != null) {
                v.setPublisherNickname(pub.getNickname());
                v.setPublisherAvatar(pub.getAvatar());
            }
            v.setCity(s.getCity());
            v.setName(s.getName());
            v.setSpecies(s.getSpecies());
            v.setBreed(s.getBreed());
            v.setGender(s.getGender());
            v.setAgeMonth(s.getAgeMonth());
            v.setSize(s.getSize());
            v.setVaccinated(s.getVaccinated());
            v.setNeutered(s.getNeutered());
            v.setDewormed(s.getDewormed());
            v.setHealth(s.getHealth());
            v.setPersonality(s.getPersonality());
            v.setStory(s.getStory());
            v.setCover(s.getCover());
            v.setImages(s.getImagesJson() == null ? new ArrayList<>() : JSONUtil.toList(s.getImagesJson(), String.class));
            v.setStatus(s.getStatus());
            v.setStatusText(statusText(s.getStatus()));
            v.setRejectReason(s.getRejectReason());
            v.setReviewerId(s.getReviewerId());
            User reviewer = users.get(s.getReviewerId());
            if (reviewer != null) {
                v.setReviewerName(reviewer.getNickname());
            }
            v.setReviewTime(s.getReviewTime());
            v.setShelterId(s.getShelterId());
            Shelter sh = shelterMap.get(s.getShelterId());
            if (sh != null) {
                v.setShelterName(sh.getName());
            }
            v.setPetId(s.getPetId());
            if (forAdmin) {
                Shelter suggested = suggestShelter(s.getCity(), shelters);
                if (suggested != null) {
                    v.setSuggestedShelterId(suggested.getId());
                    v.setSuggestedShelterName(suggested.getName());
                }
            }
            v.setCreateTime(s.getCreateTime());
            v.setUpdateTime(s.getUpdateTime());
            vos.add(v);
        }
        return vos;
    }

    private static String statusText(Integer status) {
        if (status == null) {
            return "";
        }
        switch (status) {
            case PetSubmission.STATUS_PENDING:
                return "待审核";
            case PetSubmission.STATUS_APPROVED:
                return "已通过";
            case PetSubmission.STATUS_REJECTED:
                return "已驳回";
            case PetSubmission.STATUS_WITHDRAWN:
                return "已撤回";
            default:
                return "未知";
        }
    }

    /** 按发布人城市推荐归属救助站：使用 CityUtils.cityOfAddress 精确匹配城市。 */
    private static Shelter suggestShelter(String city, List<Shelter> shelters) {
        String c = normalizeCity(city);
        if (c.isEmpty()) {
            return null;
        }
        for (Shelter sh : shelters) {
            if (c.equals(com.zhuazhua.common.CityUtils.cityOfAddress(sh.getAddress()))) {
                return sh;
            }
        }
        return null;
    }

    private static String normalizeCity(String city) {
        String s = trim(city);
        return s.endsWith("市") ? s.substring(0, s.length() - 1) : s;
    }

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }
}
