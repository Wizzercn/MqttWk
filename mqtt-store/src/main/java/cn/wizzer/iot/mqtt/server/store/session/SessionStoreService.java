/**
 * Created by wizzer on 2018
 */

package cn.wizzer.iot.mqtt.server.store.session;

import cn.wizzer.iot.mqtt.server.common.session.ISessionStoreService;
import cn.wizzer.iot.mqtt.server.common.session.SessionStore;
import cn.wizzer.iot.mqtt.server.store.util.StoreUtil;
import com.alibaba.fastjson.JSON;
import org.nutz.integration.jedis.RedisService;
import org.nutz.ioc.loader.annotation.Inject;
import org.nutz.ioc.loader.annotation.IocBean;
import org.nutz.lang.Strings;
import org.nutz.lang.util.NutMap;

/**
 * 会话存储服务
 */
@IocBean
public class SessionStoreService implements ISessionStoreService {
    private final static String CACHE_PRE = "mqttwk:session:";
    @Inject
    private RedisService redisService;

    @Override
    public void put(String clientId, SessionStore sessionStore, int expire) {
        //SessionStore对象不能正常转为JSON,使用工具类类解决
        NutMap nutMap = StoreUtil.transPublishToMapBeta(sessionStore);
        if (nutMap != null) {
            if (expire > 0) {
                redisService.setex(CACHE_PRE + clientId, expire, JSON.toJSONString(nutMap));
            } else {
                redisService.set(CACHE_PRE + clientId, JSON.toJSONString(nutMap));
            }
        }

    }

    @Override
    public void expire(String clientId, int expire) {
        redisService.expire(CACHE_PRE + clientId, expire);
    }


    @Override
    public SessionStore get(String clientId) {
        String jsonObj = redisService.get(CACHE_PRE + clientId);
        if (Strings.isNotBlank(jsonObj)) {
            NutMap nutMap = JSON.parseObject(jsonObj, NutMap.class);
            return StoreUtil.mapTransToPublishMsgBeta(nutMap);
        }
        return null;
    }

    @Override
    public boolean containsKey(String clientId) {
        return redisService.exists(CACHE_PRE + clientId);
    }


    @Override
    public void detach(String clientId, String channelId, long expiry) {
        // Compare the owner and detach atomically so a late close cannot expire a replacement connection.
        String script = "local raw=redis.call('get',KEYS[1]); if not raw then return 0 end; "
                + "local s=cjson.decode(raw); if s.channelId~=ARGV[1] then return 0 end; "
                + "if ARGV[2]=='0' then return redis.call('del',KEYS[1]) end; "
                + "s.channelId=nil; s.hasWillMessage=false; redis.call('set',KEYS[1],cjson.encode(s)); "
                + "if ARGV[2]~='4294967295' then redis.call('expire',KEYS[1],ARGV[2]) end; return 1";
        redisService.eval(script, 1, CACHE_PRE + clientId, channelId, Long.toString(expiry));
    }

    @Override
    public void remove(String clientId) {
        redisService.del(CACHE_PRE + clientId);
    }

}
