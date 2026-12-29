package com.zhuazhua;

import cn.hutool.crypto.digest.BCrypt;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.rabbitmq.client.Channel;
import com.zhuazhua.cache.CacheClient;
import com.zhuazhua.common.AuditLogService;
import com.zhuazhua.common.BizException;
import com.zhuazhua.common.CityUtils;
import com.zhuazhua.common.PageResult;
import com.zhuazhua.common.RedisIdWorker;
import com.zhuazhua.module.community.controller.AdminPostController;
import com.zhuazhua.module.community.dto.CommentVO;
import com.zhuazhua.module.community.entity.Post;
import com.zhuazhua.module.community.entity.PostComment;
import com.zhuazhua.module.community.mapper.PostCommentMapper;
import com.zhuazhua.module.community.mapper.PostMapper;
import com.zhuazhua.module.community.service.CommunityService;
import com.zhuazhua.module.mall.dto.SupplyOrderForm;
import com.zhuazhua.module.mall.dto.SupplyOrderVO;
import com.zhuazhua.module.mall.entity.FlashActivity;
import com.zhuazhua.module.mall.entity.MallOrder;
import com.zhuazhua.module.mall.entity.MallProduct;
import com.zhuazhua.module.mall.entity.SupplyOrder;
import com.zhuazhua.module.mall.mapper.FlashActivityMapper;
import com.zhuazhua.module.mall.mapper.MallOrderMapper;
import com.zhuazhua.module.mall.mapper.MallProductMapper;
import com.zhuazhua.module.mall.mapper.SupplyOrderMapper;
import com.zhuazhua.module.mall.service.FlashService;
import com.zhuazhua.module.mall.service.MallService;
import com.zhuazhua.module.mall.service.OrderService;
import com.zhuazhua.module.mall.service.OrderTimeoutJob;
import com.zhuazhua.module.mall.service.OrderTxService;
import com.zhuazhua.module.mall.service.SupplyService;
import com.zhuazhua.module.pet.entity.AdoptionApplication;
import com.zhuazhua.module.pet.entity.Pet;
import com.zhuazhua.module.pet.mapper.AdoptionApplicationMapper;
import com.zhuazhua.module.pet.mapper.PetMapper;
import com.zhuazhua.module.pet.service.AdoptionService;
import com.zhuazhua.module.pet.service.PetService;
import com.zhuazhua.module.shelter.controller.AdminPlatformController;
import com.zhuazhua.module.shelter.controller.AdminShelterController;
import com.zhuazhua.module.shelter.entity.AuditLog;
import com.zhuazhua.module.shelter.entity.DailyStat;
import com.zhuazhua.module.shelter.entity.Shelter;
import com.zhuazhua.module.shelter.mapper.AuditLogMapper;
import com.zhuazhua.module.shelter.mapper.DailyStatMapper;
import com.zhuazhua.module.shelter.mapper.ShelterMapper;
import com.zhuazhua.module.shelter.service.ShelterService;
import com.zhuazhua.module.user.controller.UploadController;
import com.zhuazhua.module.user.dto.ChangePasswordForm;
import com.zhuazhua.module.user.dto.PasswordLoginForm;
import com.zhuazhua.module.user.entity.User;
import com.zhuazhua.module.user.mapper.UserMapper;
import com.zhuazhua.module.user.service.AuthService;
import com.zhuazhua.module.user.service.MessageService;
import com.zhuazhua.mq.OrderDlqConsumer;
import com.zhuazhua.mq.OrderMessage;
import com.zhuazhua.security.AuthInterceptor;
import com.zhuazhua.security.LoginUser;
import com.zhuazhua.security.SessionKeys;
import com.zhuazhua.security.UserHolder;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.method.HandlerMethod;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 覆盖本次全量体检修复的核心单测（纯 Mockito，无外部 DB/MQ 依赖）。 */
class AuditRemediationUnitTests {
    @TempDir
    Path tempDir;

    @BeforeAll
    static void initMybatisTableInfo() {
        MybatisConfiguration config = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(config, "");
        for (Class<?> entity : List.of(
                Pet.class,
                AdoptionApplication.class,
                MallProduct.class,
                MallOrder.class,
                FlashActivity.class,
                SupplyOrder.class,
                Post.class,
                PostComment.class,
                Shelter.class,
                DailyStat.class,
                AuditLog.class,
                User.class
        )) {
            TableInfoHelper.initTableInfo(assistant, entity);
        }
    }

    @AfterEach
    void clearContext() {
        UserHolder.clear();
    }

    @Test
    void bug01_supplyOrderPositivePriceStartsWaitPay_andPayCancelWork() {
        SupplyService service = new SupplyService();
        MallProductMapper productMapper = mock(MallProductMapper.class);
        SupplyOrderMapper orderMapper = mock(SupplyOrderMapper.class);
        ShelterMapper shelterMapper = mock(ShelterMapper.class);
        UserMapper userMapper = mock(UserMapper.class);
        RedisIdWorker idWorker = mock(RedisIdWorker.class);
        MessageService messageService = mock(MessageService.class);

        ReflectionTestUtils.setField(service, "productMapper", productMapper);
        ReflectionTestUtils.setField(service, "orderMapper", orderMapper);
        ReflectionTestUtils.setField(service, "shelterMapper", shelterMapper);
        ReflectionTestUtils.setField(service, "userMapper", userMapper);
        ReflectionTestUtils.setField(service, "idWorker", idWorker);
        ReflectionTestUtils.setField(service, "messageService", messageService);
        ReflectionTestUtils.setField(service, "allowMockPay", false);

        MallProduct product = new MallProduct();
        product.setId(10L);
        product.setShelterId(1L);
        product.setName("公益猫粮");
        product.setPrice(new BigDecimal("49.90"));
        product.setStock(20);
        product.setStatus(1);
        when(productMapper.selectById(10L)).thenReturn(product);
        when(productMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        when(productMapper.selectBatchIds(anyCollection())).thenReturn(List.of(product));
        when(idWorker.nextId("supply")).thenReturn(123456789L);

        SupplyOrderForm form = new SupplyOrderForm();
        form.setQuantity(2);
        form.setReceiver("李四");
        form.setReceiverPhone("13812345678");
        form.setAddress("上海市浦东新区测试路1号");

        SupplyOrderVO vo = service.buy(10L, 99L, form);
        assertEquals(SupplyOrder.WAIT_PAY, vo.getStatus());
        assertEquals("待支付", vo.getStatusName());
        assertEquals(0, new BigDecimal("99.80").compareTo(vo.getAmount()));

        SupplyOrder stored = new SupplyOrder();
        stored.setId(1L);
        stored.setOrderNo(123456789L);
        stored.setProductId(10L);
        stored.setUserId(99L);
        stored.setQuantity(2);
        stored.setStatus(SupplyOrder.WAIT_PAY);
        when(orderMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(stored);

        // 生产默认关闭 Mock 支付，调用 pay 应失败
        assertThrows(BizException.class, () -> service.pay(99L, 123456789L));

        // 开启 Mock 支付后应可流转 0->1
        ReflectionTestUtils.setField(service, "allowMockPay", true);
        when(orderMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        assertDoesNotThrow(() -> service.pay(99L, 123456789L));

        // 取消订单应回补库存
        service.cancel(99L, 123456789L);
        verify(productMapper, atLeast(2)).update(isNull(), any(LambdaUpdateWrapper.class));
    }

    @Test
    void bug02_adminPostBlocksCrossCityForShelterAdmin_allowsPlatformAdmin() {
        AdminPostController controller = new AdminPostController();
        PostMapper postMapper = mock(PostMapper.class);
        ShelterMapper shelterMapper = mock(ShelterMapper.class);
        MessageService messageService = mock(MessageService.class);
        AuditLogService auditLogService = mock(AuditLogService.class);

        ReflectionTestUtils.setField(controller, "postMapper", postMapper);
        ReflectionTestUtils.setField(controller, "shelterMapper", shelterMapper);
        ReflectionTestUtils.setField(controller, "messageService", messageService);
        ReflectionTestUtils.setField(controller, "auditLogService", auditLogService);

        Post beijingPost = new Post();
        beijingPost.setId(88L);
        beijingPost.setUserId(7L);
        beijingPost.setCity("北京");
        beijingPost.setStatus(1);
        when(postMapper.selectById(88L)).thenReturn(beijingPost);
        when(postMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);

        Shelter shanghaiShelter = new Shelter();
        shanghaiShelter.setId(1L);
        shanghaiShelter.setAddress("上海市浦东新区阳光路88号");
        when(shelterMapper.selectById(1L)).thenReturn(shanghaiShelter);

        LoginUser shelterAdmin = new LoginUser();
        shelterAdmin.setUserId(1L);
        shelterAdmin.setRole(LoginUser.ROLE_SHELTER_ADMIN);
        shelterAdmin.setShelterId(1L);
        UserHolder.set(shelterAdmin);
        UserHolder.setShelterScope(1L);

        BizException ex = assertThrows(BizException.class, () -> controller.takedown(88L, "违规"));
        assertEquals(403, ex.getCode());
        verify(postMapper, never()).update(isNull(), any(LambdaUpdateWrapper.class));

        LoginUser platformAdmin = new LoginUser();
        platformAdmin.setUserId(999L);
        platformAdmin.setRole(LoginUser.ROLE_PLATFORM_ADMIN);
        UserHolder.set(platformAdmin);
        UserHolder.setShelterScope(null);

        assertEquals(200, controller.takedown(88L, "全站治理").getCode());
        verify(auditLogService).record(eq("TAKEDOWN_POST"), eq("post:88"), contains("全站治理"));
    }

    @Test
    void bug03_repeatOrderRestoresStockOnly_andDlqDoesNotAckOnFailure() throws Exception {
        OrderService orderService = new OrderService();
        RedissonClient redisson = mock(RedissonClient.class);
        RLock lock = mock(RLock.class);
        OrderTxService txService = mock(OrderTxService.class);
        FlashService flashService = mock(FlashService.class);

        ReflectionTestUtils.setField(orderService, "redisson", redisson);
        ReflectionTestUtils.setField(orderService, "txService", txService);
        ReflectionTestUtils.setField(orderService, "flashService", flashService);

        when(redisson.getLock(anyString())).thenReturn(lock);
        when(lock.tryLock(5, TimeUnit.SECONDS)).thenReturn(true);
        when(lock.isHeldByCurrentThread()).thenReturn(true);
        doThrow(new BizException(com.zhuazhua.common.ErrorCode.CONFLICT, OrderTxService.MSG_ALREADY_ORDERED))
                .when(txService).create(any(OrderMessage.class));

        OrderMessage om = new OrderMessage();
        om.setOrderNo(1001L);
        om.setActivityId(5L);
        om.setUserId(22L);
        orderService.createOrder(om);

        verify(flashService).rollbackStockOnly(5L);
        verify(flashService, never()).rollbackQualification(anyLong(), anyLong());
        verify(flashService).markFailed(1001L, OrderTxService.MSG_ALREADY_ORDERED);

        // DLQ 补偿抛异常时必须 nack(requeue=true) 而不是 basicAck
        OrderDlqConsumer dlq = new OrderDlqConsumer();
        OrderService failingOrderService = mock(OrderService.class);
        doThrow(new RuntimeException("redis down")).when(failingOrderService).fail(any(OrderMessage.class), anyString());
        ReflectionTestUtils.setField(dlq, "orderService", failingOrderService);

        MessageProperties props = new MessageProperties();
        props.setDeliveryTag(77L);
        Message msg = new Message(JSONUtil.toJsonStr(om).getBytes(StandardCharsets.UTF_8), props);
        Channel channel = mock(Channel.class);
        dlq.onDead(msg, channel);

        verify(channel).basicNack(77L, false, true);
        verify(channel, never()).basicAck(77L, false);
    }

    @Test
    void bug04_petStatusMachineRejectsReviewingAndInvalidStatus() {
        PetService petService = new PetService();
        PetMapper petMapper = mock(PetMapper.class);
        CacheClient cache = mock(CacheClient.class);
        ReflectionTestUtils.setField(petService, "petMapper", petMapper);
        ReflectionTestUtils.setField(petService, "cacheClient", cache);

        assertThrows(BizException.class, () -> petService.changeStatus(1L, 2));
        assertThrows(BizException.class, () -> petService.changeStatus(1L, 99));

        Pet reviewing = new Pet();
        reviewing.setId(1L);
        reviewing.setStatus(PetService.STATUS_REVIEWING);
        when(petMapper.selectById(1L)).thenReturn(reviewing);

        BizException conflict = assertThrows(BizException.class, () -> petService.changeStatus(1L, PetService.STATUS_OFFLINE));
        assertEquals(409, conflict.getCode());

        Pet waiting = new Pet();
        waiting.setId(2L);
        waiting.setStatus(PetService.STATUS_WAITING);
        when(petMapper.selectById(2L)).thenReturn(waiting);
        when(petMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        assertDoesNotThrow(() -> petService.changeStatus(2L, PetService.STATUS_OFFLINE));
        verify(cache).delete(PetService.CACHE_PREFIX + 2L);
    }

    @Test
    void bug05_adminContactReturnsPlainPhoneAndAudits() {
        AdoptionService service = new AdoptionService();
        AdoptionApplicationMapper appMapper = mock(AdoptionApplicationMapper.class);
        AuditLogService audit = mock(AuditLogService.class);
        ReflectionTestUtils.setField(service, "appMapper", appMapper);
        ReflectionTestUtils.setField(service, "auditLogService", audit);

        AdoptionApplication app = new AdoptionApplication();
        app.setId(5L);
        app.setAppNo("AD5");
        app.setRealName("王五");
        app.setPhone("13912345678");
        app.setStatus(0);
        when(appMapper.selectById(5L)).thenReturn(app);

        Map<String, String> contact = service.adminContact(5L);
        assertEquals("13912345678", contact.get("phone"));
        verify(audit).record(eq("VIEW_ADOPTION_CONTACT"), eq("adoption:5"), contains("AD5"));
    }

    @Test
    void bug06_authLocksAfterRepeatedFailuresAndRevokesSessions() {
        AuthService auth = new AuthService();
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        SetOperations<String, String> setOps = mock(SetOperations.class);
        UserMapper userMapper = mock(UserMapper.class);

        when(redis.opsForValue()).thenReturn(valueOps);
        when(redis.opsForSet()).thenReturn(setOps);
        ReflectionTestUtils.setField(auth, "redis", redis);
        ReflectionTestUtils.setField(auth, "userMapper", userMapper);

        when(valueOps.get(SessionKeys.LOGIN_FAIL_PREFIX + "admin1")).thenReturn("5");
        PasswordLoginForm form = new PasswordLoginForm();
        form.setUsername("admin1");
        form.setPassword("wrong");

        BizException locked = assertThrows(BizException.class, () -> auth.loginByPassword(form));
        assertEquals(403, locked.getCode());

        when(setOps.members(SessionKeys.USER_TOKENS_PREFIX + "42")).thenReturn(Set.of("t1", "t2"));
        auth.revokeUserSessions(42L);
        verify(redis).delete(argThat((java.util.Collection<String> keys) ->
                keys.contains(SessionKeys.TOKEN_PREFIX + "t1")
                        && keys.contains(SessionKeys.TOKEN_PREFIX + "t2")
                        && keys.contains(SessionKeys.USER_TOKENS_PREFIX + "42")));
    }

    @Test
    void bug10_shelterCertPreventsDowngradeFromCertified() {
        ShelterService service = new ShelterService();
        ShelterMapper shelterMapper = mock(ShelterMapper.class);
        ReflectionTestUtils.setField(service, "shelterMapper", shelterMapper);

        Shelter certified = new Shelter();
        certified.setId(1L);
        certified.setCertStatus(2);
        when(shelterMapper.selectById(1L)).thenReturn(certified);

        BizException ex = assertThrows(BizException.class, () -> service.submitCert(1L, "/admin/shelter/cert/file/20261225/a.png"));
        assertEquals(409, ex.getCode());
    }

    @Test
    void bug12_uploadWithoutExtensionRejectsWithBizExceptionNotNpe() {
        UploadController controller = new UploadController();
        ReflectionTestUtils.setField(controller, "uploadDir", tempDir.toString());
        MockMultipartFile noExt = new MockMultipartFile("file", "noext", "image/png", new byte[]{1, 2, 3});
        assertThrows(BizException.class, () -> controller.upload(noExt));
        assertEquals("北京", CityUtils.normalize("北京市"));
        assertEquals("武汉", CityUtils.cityOfAddress("湖北省武汉市洪山区光谷大道1号"));
    }

    @Test
    void timeoutOrderAutoCancel_restoresSupplyAndMallStock() throws Exception {
        SupplyOrderMapper supplyOrderMapper = mock(SupplyOrderMapper.class);
        MallOrderMapper mallOrderMapper = mock(MallOrderMapper.class);
        MallProductMapper productMapper = mock(MallProductMapper.class);
        FlashActivityMapper activityMapper = mock(FlashActivityMapper.class);
        FlashService flashService = mock(FlashService.class);
        MessageService messageService = mock(MessageService.class);
        RedissonClient redisson = mock(RedissonClient.class);
        RLock lock = mock(RLock.class);

        when(redisson.getLock(OrderTimeoutJob.LOCK_KEY)).thenReturn(lock);
        when(lock.tryLock(0, 50, TimeUnit.SECONDS)).thenReturn(true);
        when(lock.isHeldByCurrentThread()).thenReturn(true);

        SupplyOrder supplyOrder = new SupplyOrder();
        supplyOrder.setId(11L);
        supplyOrder.setOrderNo(20001L);
        supplyOrder.setProductId(5L);
        supplyOrder.setUserId(3L);
        supplyOrder.setQuantity(2);
        supplyOrder.setStatus(SupplyOrder.WAIT_PAY);
        supplyOrder.setCreateTime(LocalDateTime.now().minusMinutes(20));
        when(supplyOrderMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(supplyOrder));
        when(supplyOrderMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);

        MallOrder mallOrder = new MallOrder();
        mallOrder.setId(22L);
        mallOrder.setOrderNo(30001L);
        mallOrder.setActivityId(7L);
        mallOrder.setUserId(4L);
        mallOrder.setStatus(MallOrder.WAIT_PAY);
        mallOrder.setCreateTime(LocalDateTime.now().minusMinutes(20));
        when(mallOrderMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(mallOrder));
        when(mallOrderMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);

        SupplyService supplyService = new SupplyService();
        ReflectionTestUtils.setField(supplyService, "orderMapper", supplyOrderMapper);
        ReflectionTestUtils.setField(supplyService, "productMapper", productMapper);
        ReflectionTestUtils.setField(supplyService, "messageService", messageService);

        MallService mallService = new MallService();
        ReflectionTestUtils.setField(mallService, "orderMapper", mallOrderMapper);
        ReflectionTestUtils.setField(mallService, "activityMapper", activityMapper);
        ReflectionTestUtils.setField(mallService, "flashService", flashService);
        ReflectionTestUtils.setField(mallService, "messageService", messageService);

        OrderTimeoutJob job = new OrderTimeoutJob();
        ReflectionTestUtils.setField(job, "supplyOrderMapper", supplyOrderMapper);
        ReflectionTestUtils.setField(job, "mallOrderMapper", mallOrderMapper);
        ReflectionTestUtils.setField(job, "supplyService", supplyService);
        ReflectionTestUtils.setField(job, "mallService", mallService);
        ReflectionTestUtils.setField(job, "redisson", redisson);

        job.cancelExpiredUnpaidOrders();

        verify(productMapper).update(isNull(), any(LambdaUpdateWrapper.class));
        verify(activityMapper).restoreStock(7L);
        verify(flashService).rollbackQualification(7L, 4L);
        verify(lock).unlock();
    }

    @Test
    void dailyStatArchive_usesLockAndPersistsPageViews() throws Exception {
        ShelterService service = new ShelterService();
        ShelterMapper shelterMapper = mock(ShelterMapper.class);
        PetMapper petMapper = mock(PetMapper.class);
        AdoptionApplicationMapper appMapper = mock(AdoptionApplicationMapper.class);
        MallOrderMapper orderMapper = mock(MallOrderMapper.class);
        DailyStatMapper statMapper = mock(DailyStatMapper.class);
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        RedissonClient redisson = mock(RedissonClient.class);
        RLock lock = mock(RLock.class);

        when(redis.opsForValue()).thenReturn(valueOps);
        when(valueOps.increment(ShelterService.pvKey(1L, LocalDate.now()))).thenReturn(1L);
        LocalDate yesterday = LocalDate.now().minusDays(1);
        when(valueOps.get(ShelterService.pvKey(1L, yesterday))).thenReturn("42");

        when(redisson.getLock(ShelterService.ARCHIVE_LOCK_PREFIX + yesterday)).thenReturn(lock);
        when(lock.tryLock(0, 120, TimeUnit.SECONDS)).thenReturn(true);
        when(lock.isHeldByCurrentThread()).thenReturn(true);

        Shelter s1 = new Shelter();
        s1.setId(1L);
        when(shelterMapper.selectList(isNull())).thenReturn(List.of(s1));
        when(petMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(1L);
        when(appMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(2L);
        when(orderMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(3L);
        when(statMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);

        ReflectionTestUtils.setField(service, "shelterMapper", shelterMapper);
        ReflectionTestUtils.setField(service, "petMapper", petMapper);
        ReflectionTestUtils.setField(service, "appMapper", appMapper);
        ReflectionTestUtils.setField(service, "orderMapper", orderMapper);
        ReflectionTestUtils.setField(service, "statMapper", statMapper);
        ReflectionTestUtils.setField(service, "redis", redis);
        ReflectionTestUtils.setField(service, "redisson", redisson);

        service.recordPageView(1L);
        verify(redis).expire(ShelterService.pvKey(1L, LocalDate.now()), Duration.ofDays(3));

        service.archiveYesterdayStats();
        verify(statMapper).insert(argThat((DailyStat ds) ->
                ds.getShelterId().equals(1L) && Integer.valueOf(42).equals(ds.getPageViews())));
        verify(lock).unlock();
    }

    @Test
    void changePassword_validatesOldAndRevokesSessions() {
        AuthService auth = new AuthService();
        UserMapper userMapper = mock(UserMapper.class);
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        SetOperations<String, String> setOps = mock(SetOperations.class);
        AuditLogService audit = mock(AuditLogService.class);

        when(redis.opsForSet()).thenReturn(setOps);
        when(setOps.members(SessionKeys.USER_TOKENS_PREFIX + "9")).thenReturn(Set.of("tokA"));

        User user = new User();
        user.setId(9L);
        user.setPasswordHash(BCrypt.hashpw("oldPass1"));
        when(userMapper.selectById(9L)).thenReturn(user);

        ReflectionTestUtils.setField(auth, "userMapper", userMapper);
        ReflectionTestUtils.setField(auth, "redis", redis);
        ReflectionTestUtils.setField(auth, "auditLogService", audit);

        ChangePasswordForm wrongOld = new ChangePasswordForm();
        wrongOld.setOldPassword("wrongPass");
        wrongOld.setNewPassword("newPass1");
        wrongOld.setConfirmPassword("newPass1");
        assertThrows(BizException.class, () -> auth.changePassword(9L, wrongOld));

        ChangePasswordForm valid = new ChangePasswordForm();
        valid.setOldPassword("oldPass1");
        valid.setNewPassword("newPass1");
        valid.setConfirmPassword("newPass1");
        auth.changePassword(9L, valid);

        verify(userMapper).updateById(argThat((User u) ->
                u.getId().equals(9L) && BCrypt.checkpw("newPass1", u.getPasswordHash())));
        verify(redis).delete(argThat((java.util.Collection<String> keys) ->
                keys.contains(SessionKeys.TOKEN_PREFIX + "tokA")));
        verify(audit).record(eq("CHANGE_PASSWORD"), eq("user:9"), anyString());
    }

    @Test
    void auditLogService_persistsAndSwallowsDbFailure() {
        AuditLogService service = new AuditLogService();
        AuditLogMapper mapper = mock(AuditLogMapper.class);
        ReflectionTestUtils.setField(service, "auditLogMapper", mapper);

        LoginUser u = new LoginUser();
        u.setUserId(11L);
        u.setRole(LoginUser.ROLE_PLATFORM_ADMIN);
        UserHolder.set(u);

        service.record("TEST_ACTION", "target:1", "ok");
        verify(mapper).insert(argThat((AuditLog log) ->
                "TEST_ACTION".equals(log.getAction()) && Long.valueOf(11L).equals(log.getOperatorId())));

        doThrow(new RuntimeException("db down")).when(mapper).insert(any(AuditLog.class));
        assertDoesNotThrow(() -> service.record("TEST_ACTION", "target:2", "should not throw"));
    }

    @Test
    void platformAdmin_cannotDisableSelf() {
        ShelterService service = new ShelterService();
        UserMapper userMapper = mock(UserMapper.class);
        ReflectionTestUtils.setField(service, "userMapper", userMapper);

        LoginUser self = new LoginUser();
        self.setUserId(11L);
        self.setRole(LoginUser.ROLE_PLATFORM_ADMIN);
        UserHolder.set(self);

        BizException ex = assertThrows(BizException.class, () -> service.updateUserStatus(11L, 0, "self ban"));
        assertEquals(400, ex.getCode());
        verify(userMapper, never()).updateById(any(User.class));
    }

    @Test
    void adminShelterCertFile_enforcesOwnerAndAllowsPlatformAdmin() throws Exception {
        Path dayDir = tempDir.resolve("20261225");
        Files.createDirectories(dayDir);
        Path img = dayDir.resolve("cert_abc123.png");
        byte[] pngHeader = {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0x00};
        Files.write(img, pngHeader);

        AdminShelterController controller = new AdminShelterController();
        ShelterService shelterService = mock(ShelterService.class);
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(valueOps);
        ReflectionTestUtils.setField(controller, "service", shelterService);
        ReflectionTestUtils.setField(controller, "redis", redis);
        ReflectionTestUtils.setField(controller, "privateUploadDir", tempDir.toString());

        String certUrl = "/admin/shelter/cert/file/20261225/cert_abc123.png";
        Shelter s1 = new Shelter();
        s1.setId(1L);
        s1.setCertImage(certUrl);
        when(shelterService.profile(1L)).thenReturn(s1);

        Shelter s2 = new Shelter();
        s2.setId(2L);
        s2.setCertImage("/admin/shelter/cert/file/20261225/other.png");
        when(shelterService.profile(2L)).thenReturn(s2);

        // 1. PLATFORM_ADMIN 可访问
        LoginUser platform = new LoginUser();
        platform.setUserId(11L);
        platform.setRole(LoginUser.ROLE_PLATFORM_ADMIN);
        UserHolder.set(platform);
        UserHolder.setShelterScope(null);
        ResponseEntity<?> platformResp = controller.certFile("20261225", "cert_abc123.png");
        assertEquals(200, platformResp.getStatusCodeValue());

        // 2. 归属救助站管理员（certImage 匹配）可访问
        LoginUser owner = new LoginUser();
        owner.setUserId(1L);
        owner.setRole(LoginUser.ROLE_SHELTER_ADMIN);
        owner.setShelterId(1L);
        UserHolder.set(owner);
        UserHolder.setShelterScope(1L);
        ResponseEntity<?> ownerResp = controller.certFile("20261225", "cert_abc123.png");
        assertEquals(200, ownerResp.getStatusCodeValue());

        // 3. 刚上传尚未提交（Redis cert:owner 匹配）也可访问
        when(shelterService.profile(2L)).thenReturn(s2);
        when(valueOps.get("cert:owner:20261225/cert_abc123.png")).thenReturn("2");
        LoginUser uploadedOwner = new LoginUser();
        uploadedOwner.setUserId(2L);
        uploadedOwner.setRole(LoginUser.ROLE_SHELTER_ADMIN);
        uploadedOwner.setShelterId(2L);
        UserHolder.set(uploadedOwner);
        UserHolder.setShelterScope(2L);
        assertEquals(200, controller.certFile("20261225", "cert_abc123.png").getStatusCodeValue());

        // 4. 非归属救助站管理员访问被 403 拒绝
        when(valueOps.get("cert:owner:20261225/cert_abc123.png")).thenReturn("1");
        BizException forbidden = assertThrows(BizException.class, () -> controller.certFile("20261225", "cert_abc123.png"));
        assertEquals(403, forbidden.getCode());
    }

    @Test
    void authInterceptor_enforcesPlatformAndShelterRoles() throws Exception {
        AuthInterceptor interceptor = new AuthInterceptor();
        AdminPlatformController platformCtrl = new AdminPlatformController();
        AdminShelterController shelterCtrl = new AdminShelterController();

        Method platformUsers = AdminPlatformController.class.getMethod("users", String.class, String.class, Integer.class, int.class, int.class);
        Method shelterDashboard = AdminShelterController.class.getMethod("dashboard");
        Method shelterCertFile = AdminShelterController.class.getMethod("certFile", String.class, String.class);

        LoginUser platformAdmin = new LoginUser();
        platformAdmin.setUserId(11L);
        platformAdmin.setRole(LoginUser.ROLE_PLATFORM_ADMIN);
        LoginUser shelterAdmin = new LoginUser();
        shelterAdmin.setUserId(1L);
        shelterAdmin.setRole(LoginUser.ROLE_SHELTER_ADMIN);
        shelterAdmin.setShelterId(1L);

        // PLATFORM_ADMIN -> /admin/platform/users 允许且 shelterScope == null
        UserHolder.set(platformAdmin);
        MockHttpServletResponse resp1 = new MockHttpServletResponse();
        assertTrue(interceptor.preHandle(new MockHttpServletRequest("GET", "/admin/platform/users"), resp1, new HandlerMethod(platformCtrl, platformUsers)));
        assertNull(UserHolder.shelterScope());

        // SHELTER_ADMIN -> /admin/platform/users 拒绝 403
        UserHolder.set(shelterAdmin);
        MockHttpServletResponse resp2 = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(new MockHttpServletRequest("GET", "/admin/platform/users"), resp2, new HandlerMethod(platformCtrl, platformUsers)));
        assertEquals(403, resp2.getStatus());

        // PLATFORM_ADMIN -> /admin/dashboard（无 @RequireRole 默认仅 SHELTER_ADMIN）拒绝 403
        UserHolder.set(platformAdmin);
        MockHttpServletResponse resp3 = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(new MockHttpServletRequest("GET", "/admin/dashboard"), resp3, new HandlerMethod(shelterCtrl, shelterDashboard)));
        assertEquals(403, resp3.getStatus());

        // PLATFORM_ADMIN -> /admin/shelter/cert/file/...（显式放行双角色）允许
        UserHolder.set(platformAdmin);
        MockHttpServletResponse resp4 = new MockHttpServletResponse();
        assertTrue(interceptor.preHandle(new MockHttpServletRequest("GET", "/admin/shelter/cert/file/20261225/a.png"), resp4, new HandlerMethod(shelterCtrl, shelterCertFile)));
    }

    @Test
    void communityComments_populatesReplyNicknameAndNotifiesParent() {
        CommunityService service = new CommunityService();
        PostMapper postMapper = mock(PostMapper.class);
        PostCommentMapper commentMapper = mock(PostCommentMapper.class);
        UserMapper userMapper = mock(UserMapper.class);
        MessageService messageService = mock(MessageService.class);

        ReflectionTestUtils.setField(service, "postMapper", postMapper);
        ReflectionTestUtils.setField(service, "commentMapper", commentMapper);
        ReflectionTestUtils.setField(service, "userMapper", userMapper);
        ReflectionTestUtils.setField(service, "messageService", messageService);

        Post post = new Post();
        post.setId(50L);
        post.setUserId(1L);
        post.setStatus(1);
        when(postMapper.selectById(50L)).thenReturn(post);

        PostComment parent = new PostComment();
        parent.setId(100L);
        parent.setPostId(50L);
        parent.setUserId(2L);
        parent.setParentId(0L);
        parent.setContent("好可爱");
        parent.setStatus(1);

        PostComment child = new PostComment();
        child.setId(101L);
        child.setPostId(50L);
        child.setUserId(3L);
        child.setParentId(100L);
        child.setContent("谢谢");
        child.setStatus(1);

        Page<PostComment> pg = new Page<>(1, 20);
        pg.setTotal(2);
        pg.setRecords(List.of(child, parent));
        when(commentMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(pg);
        when(commentMapper.selectBatchIds(anyCollection())).thenReturn(List.of(parent));
        when(commentMapper.selectById(100L)).thenReturn(parent);

        User u2 = new User();
        u2.setId(2L);
        u2.setNickname("阿杰");
        User u3 = new User();
        u3.setId(3L);
        u3.setNickname("小暖");
        when(userMapper.selectBatchIds(anyCollection())).thenReturn(List.of(u2, u3));
        when(userMapper.selectById(3L)).thenReturn(u3);

        PageResult<CommentVO> result = service.comments(50L, 1, 20);
        assertEquals(2L, result.getTotal());
        CommentVO childVO = result.getList().get(0);
        assertEquals("阿杰", childVO.getReplyToNickname());
        assertNull(result.getList().get(1).getReplyToNickname());

        // 用户 3 回复用户 2 的评论（帖子作者为用户 1）：应同时通知帖子作者(1)与父评论作者(2)
        service.comment(3L, 50L, "确实可爱", 100L);
        verify(messageService).send(eq(1L), eq("INTERACT"), eq("有人评论了你的动态"), contains("确实可爱"), eq(50L));
        verify(messageService).send(eq(2L), eq("INTERACT"), eq("有人回复了你的评论"), contains("确实可爱"), eq(50L));
    }

    @Test
    void mallService_payCancelAndProductUpdateProtection() {
        MallService service = new MallService();
        MallOrderMapper orderMapper = mock(MallOrderMapper.class);
        MallProductMapper productMapper = mock(MallProductMapper.class);
        FlashActivityMapper activityMapper = mock(FlashActivityMapper.class);
        FlashService flashService = mock(FlashService.class);
        MessageService messageService = mock(MessageService.class);

        ReflectionTestUtils.setField(service, "orderMapper", orderMapper);
        ReflectionTestUtils.setField(service, "productMapper", productMapper);
        ReflectionTestUtils.setField(service, "activityMapper", activityMapper);
        ReflectionTestUtils.setField(service, "flashService", flashService);
        ReflectionTestUtils.setField(service, "messageService", messageService);
        ReflectionTestUtils.setField(service, "allowMockPay", false);

        MallOrder order = new MallOrder();
        order.setId(30L);
        order.setOrderNo(90001L);
        order.setActivityId(8L);
        order.setUserId(4L);
        order.setStatus(MallOrder.WAIT_PAY);
        when(orderMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(order);
        when(orderMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);

        // allowMockPay=false 默认拒绝 Mock 支付
        assertThrows(BizException.class, () -> service.payOrder(4L, 90001L));

        // 开启后允许支付流转
        ReflectionTestUtils.setField(service, "allowMockPay", true);
        assertDoesNotThrow(() -> service.payOrder(4L, 90001L));

        // 取消订单回补 DB 库存与 Redis 抢购资格
        service.cancelOrder(4L, 90001L);
        verify(activityMapper).restoreStock(8L);
        verify(flashService).rollbackQualification(8L, 4L);

        // 编辑商品时强制清空 sales 与 shelterId，防止篡改累计销量或跨站归属
        MallProduct patch = new MallProduct();
        patch.setId(5L);
        patch.setName("新猫粮");
        patch.setCategory("宠物粮");
        patch.setSales(9999);
        patch.setShelterId(99L);
        when(productMapper.updateById(any(MallProduct.class))).thenReturn(1);
        service.updateProduct(patch);
        verify(productMapper).updateById(argThat((MallProduct p) ->
                p.getId().equals(5L) && p.getSales() == null && p.getShelterId() == null));
    }

    @Test
    void adminPlatformController_usersAuditLogsAndCertReview() {
        AdminPlatformController controller = new AdminPlatformController();
        ShelterMapper shelterMapper = mock(ShelterMapper.class);
        ShelterService shelterService = mock(ShelterService.class);
        UserMapper userMapper = mock(UserMapper.class);
        AuditLogMapper auditLogMapper = mock(AuditLogMapper.class);

        ReflectionTestUtils.setField(controller, "shelterMapper", shelterMapper);
        ReflectionTestUtils.setField(controller, "shelterService", shelterService);
        ReflectionTestUtils.setField(controller, "userMapper", userMapper);
        ReflectionTestUtils.setField(controller, "auditLogMapper", auditLogMapper);

        Page<User> userPage = new Page<>(1, 10);
        userPage.setTotal(1);
        User u = new User();
        u.setId(3L);
        u.setUsername("xiaonuan");
        userPage.setRecords(List.of(u));
        when(userMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(userPage);

        PageResult<User> usersRes = controller.users("xiao", "USER", 1, 1, 10).getData();
        assertEquals(1L, usersRes.getTotal());
        assertEquals("xiaonuan", usersRes.getList().get(0).getUsername());

        Page<AuditLog> logPage = new Page<>(1, 20);
        logPage.setTotal(1);
        AuditLog entry = new AuditLog();
        entry.setAction("REVIEW_SHELTER_CERT");
        logPage.setRecords(List.of(entry));
        when(auditLogMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(logPage);

        PageResult<AuditLog> logRes = controller.auditLogs("REVIEW_SHELTER_CERT", 1, 20).getData();
        assertEquals(1L, logRes.getTotal());
        assertEquals("REVIEW_SHELTER_CERT", logRes.getList().get(0).getAction());

        // 缺少 approve 参数应报 BizException
        assertThrows(BizException.class, () -> controller.reviewCert(1L, Map.of("remark", "ok")));
        // 合法 approve 调用 shelterService.reviewCert
        assertEquals(200, controller.reviewCert(1L, Map.of("approve", true, "remark", "通过")).getCode());
        verify(shelterService).reviewCert(1L, true, "通过");
    }

    @Test
    void p0_authInterceptorBlocksMatrixAndDoubleSlashAdminBypass() throws Exception {
        AuthInterceptor interceptor = new AuthInterceptor();
        AdminShelterController shelterCtrl = new AdminShelterController();
        Method dashboard = AdminShelterController.class.getMethod("dashboard");

        LoginUser normalUser = new LoginUser();
        normalUser.setUserId(3L);
        normalUser.setRole(LoginUser.ROLE_USER);
        UserHolder.set(normalUser);

        MockHttpServletResponse r1 = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(new MockHttpServletRequest("GET", "/admin;x=1/dashboard"), r1, new HandlerMethod(shelterCtrl, dashboard)));
        assertEquals(403, r1.getStatus());

        MockHttpServletResponse r2 = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(new MockHttpServletRequest("GET", "//admin/dashboard"), r2, new HandlerMethod(shelterCtrl, dashboard)));
        assertEquals(403, r2.getStatus());
    }

    @Test
    void p1_refreshTokenInterceptorDeletesCorruptedHashWithoutUserId() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        org.springframework.data.redis.core.HashOperations<String, Object, Object> hashOps = mock(org.springframework.data.redis.core.HashOperations.class);
        when(redis.opsForHash()).thenReturn(hashOps);
        when(hashOps.entries(SessionKeys.TOKEN_PREFIX + "zombie")).thenReturn(Map.of("nickname", "ghost"));

        com.zhuazhua.security.RefreshTokenInterceptor interceptor = new com.zhuazhua.security.RefreshTokenInterceptor(redis);
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/user/me");
        req.addHeader(SessionKeys.HEADER, "zombie");
        assertTrue(interceptor.preHandle(req, new MockHttpServletResponse(), new Object()));
        verify(redis).delete(SessionKeys.TOKEN_PREFIX + "zombie");
        assertNull(UserHolder.get());
    }

    @Test
    void p1_homeControllerSanitizesPrivateCertImage() {
        com.zhuazhua.module.shelter.controller.HomeController home = new com.zhuazhua.module.shelter.controller.HomeController();
        ShelterMapper shelterMapper = mock(ShelterMapper.class);
        ReflectionTestUtils.setField(home, "shelterMapper", shelterMapper);

        Shelter s = new Shelter();
        s.setId(1L);
        s.setName("阳光救助站");
        s.setCertImage("/admin/shelter/cert/file/20261225/secret.png");
        when(shelterMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(s));
        when(shelterMapper.selectById(1L)).thenReturn(s);

        assertNull(home.shelters().getData().get(0).getCertImage());
        assertNull(home.shelter(1L).getData().getCertImage());
    }

    @Test
    void p1_submitCertRejectsExternalUrlAndReviewCertRequiresPendingStatus() {
        ShelterService service = new ShelterService();
        ShelterMapper shelterMapper = mock(ShelterMapper.class);
        ReflectionTestUtils.setField(service, "shelterMapper", shelterMapper);

        BizException badPrefix = assertThrows(BizException.class,
                () -> service.submitCert(1L, "https://evil.example.com/probe.png"));
        assertEquals(400, badPrefix.getCode());

        Shelter unsubmitted = new Shelter();
        unsubmitted.setId(2L);
        unsubmitted.setCertStatus(0);
        when(shelterMapper.selectById(2L)).thenReturn(unsubmitted);

        BizException notPending = assertThrows(BizException.class,
                () -> service.reviewCert(2L, true, "skip"));
        assertEquals(409, notPending.getCode());
    }

    @Test
    void p1_deleteCommentCascadesGrandchildReplies() {
        CommunityService service = new CommunityService();
        PostCommentMapper commentMapper = mock(PostCommentMapper.class);
        PostMapper postMapper = mock(PostMapper.class);
        ReflectionTestUtils.setField(service, "commentMapper", commentMapper);
        ReflectionTestUtils.setField(service, "postMapper", postMapper);

        PostComment child = new PostComment();
        child.setId(101L);
        PostComment grandChild = new PostComment();
        grandChild.setId(102L);
        when(commentMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1, 2);
        when(commentMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(child))
                .thenReturn(List.of(grandChild))
                .thenReturn(List.of());

        service.deleteComment(3L, 50L, 100L);
        verify(commentMapper, times(3)).selectList(any(LambdaQueryWrapper.class));
        verify(postMapper).update(isNull(), any(LambdaUpdateWrapper.class));
    }

    @Test
    void p1_traceIdFilterReplacesInvalidHeaderWithUuid() throws Exception {
        com.zhuazhua.common.TraceIdFilter filter = new com.zhuazhua.common.TraceIdFilter();
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/home");
        req.addHeader(com.zhuazhua.common.TraceIdFilter.HEADER, "bad\r\nFAKE_AUDIT");
        MockHttpServletResponse resp = new MockHttpServletResponse();
        filter.doFilter(req, resp, (r, s) -> {});
        String out = resp.getHeader(com.zhuazhua.common.TraceIdFilter.HEADER);
        assertNotNull(out);
        assertFalse(out.contains("\n") || out.contains(" "));
        assertTrue(out.matches("^[A-Za-z0-9_-]{8,64}$"));
    }
}
