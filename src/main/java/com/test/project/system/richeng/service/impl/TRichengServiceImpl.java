package com.test.project.system.richeng.service.impl;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.*;
import java.util.stream.Collectors;

import com.test.common.utils.DateUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.test.common.exception.BusinessException;
import com.test.common.utils.security.ShiroUtils;
import com.test.common.utils.text.Convert;
import com.test.project.system.richeng.domain.TRicheng;
import com.test.project.system.richeng.mapper.TRichengMapper;
import com.test.project.system.richeng.service.ITRichengService;
import com.test.project.system.user.service.IUserService;
import org.springframework.util.CollectionUtils;

/**
 * 日程管理Service业务层处理
 * 
 * @author test
 * @date 2022-04-15
 */
@Service
public class TRichengServiceImpl implements ITRichengService {
	@Autowired
	private TRichengMapper tRichengMapper;

	@Autowired
	private IUserService userService;

	private static final int RECOMMEND_NUM = 10;
	private static final String LEVEL_0 = "0";
	private static final String LEVEL_1 = "1";
	private static final String LEVEL_2 = "2";

	/**
	 * 查询日程管理
	 * 
	 * @param id 日程管理ID
	 * @return 日程管理
	 */
	@Override
	public TRicheng selectTRichengById(Long id) {
		return tRichengMapper.selectTRichengById(id);
	}

	/**
	 * 查询日程管理列表
	 * 
	 * @param tRicheng 日程管理
	 * @return 日程管理
	 */
	@Override
	public List<TRicheng> selectTRichengList(TRicheng tRicheng) {
		return tRichengMapper.selectTRichengList(tRicheng);
	}

	/**
	 * 日程智能推荐，协同过滤算法：
	 * 1. 根据当前用户的历史日程进行推荐，查询当前用户历史日程，筛选条件为非常重要，
	 *    以此类推；再根据重要，一般分别依次筛选；
	 * 2. 以上筛选如果数据小于10条，则启用其它用户日程信息进行筛选推荐，过滤条件与上一步类似，只是用户条件不一样。
	 *    再将此步骤筛选推荐的结果追加到推荐列表中。
	 * @param tRicheng 日程参数
	 * @return 推荐筛选的结果列表
	 */
	@Override
	public List<TRicheng> recommend(TRicheng tRicheng) {
		List<TRicheng> tRichengs = new ArrayList<>();
		String loginName = ShiroUtils.getSysUser().getLoginName();
		// 获取当前登录的用户信息，作为筛选条件
		tRicheng.setToUser(loginName);
		tRichengs.addAll(recommendByLevel(tRicheng));
		if (tRichengs.size() < RECOMMEND_NUM) {
			// 清空用户信息，筛选条件为全部用户
			tRicheng.setToUser(null);
			List<TRicheng> tRichengs1 = recommendByLevel(tRicheng);
			if (!CollectionUtils.isEmpty(tRichengs1)) {
				// 剔除上一步的当前用户的数据
				List<TRicheng> tRichengs2 = tRichengs1.stream().filter(
						item -> !Objects.equals(loginName, item.getToUser())).collect(Collectors.toList());
				// 缺少的个数
				int difference = RECOMMEND_NUM - tRichengs.size();
				if (tRichengs2.size() < difference) {
					// 如果列表的个数小于缺少的，则使用列表的个数为准
					difference = tRichengs2.size();
				}
				tRichengs.addAll(tRichengs2.subList(0, difference));
			}
		}
		return tRichengs;
	}
	/**
	 * 根据日程级别，从非常重要，重要，一般的顺序，以此查询过滤日程信息
	 */
	public List<TRicheng> recommendByLevel(TRicheng tRicheng) {
		List<TRicheng> tRichengs = new ArrayList<>();
		tRicheng.setJibie(LEVEL_2);
		tRichengs.addAll(tRichengMapper.selectTRichengList(tRicheng));
		if (tRichengs.size() < RECOMMEND_NUM) {
			tRicheng.setJibie(LEVEL_1);
			tRichengs.addAll(tRichengMapper.selectTRichengList(tRicheng));
		}
		if (tRichengs.size() < RECOMMEND_NUM) {
			tRicheng.setJibie(LEVEL_0);
			tRichengs.addAll(tRichengMapper.selectTRichengList(tRicheng));
		}
		return tRichengs;
	}

	/**
	 * 获取两个时间点
	 * @param interval 时间间隔（小时）
	 * @return 返回时间点
	 */
	public Date[] getCurrentAndThreeHoursLater(int interval) {
		// 获取当前系统默认时区的 ZonedDateTime
		ZonedDateTime currentZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault());
		// 将当前 ZonedDateTime 转换为 Instant 再转换为 Date
		Date currentDate = Date.from(currentZonedDateTime.toInstant());

		// 在当前时间基础上增加三小时
		ZonedDateTime threeHoursLaterZonedDateTime = currentZonedDateTime.plusHours(interval);
		// 将三小时后的 ZonedDateTime 转换为 Instant 再转换为 Date
		Date threeHoursLaterDate = Date.from(threeHoursLaterZonedDateTime.toInstant());

		// 创建一个包含两个 Date 对象的数组
		return new Date[]{currentDate, threeHoursLaterDate};
	}

	/**
	 * 新增日程管理
	 * 
	 * @param tRicheng 日程管理
	 * @return 结果
	 */
	@Override
	public int insertTRicheng(TRicheng tRicheng) {

		if (tRicheng.getUpdateBy().length() == 0) {

			TRicheng s = new TRicheng();
			s.setToUser(tRicheng.getToUser());
			List<TRicheng> list = selectTRichengList(s);
			long time0 = tRicheng.getBeginTime().getTime();
			long time1 = tRicheng.getEndTime().getTime();
			List<TRicheng> collect = list.stream().filter(e -> {
				long time = e.getBeginTime().getTime();
				long time2 = e.getEndTime().getTime();
				if ((time > time0 && time2 < time1) || // ------time0-- time------time2-----time1-------

				(time < time0 && time2 < time1 && time0 < time2) || // ------time-- time0------time2-----time1-------
				(time < time0 && time2 > time1) || // ------time-- time0------time1-----time2-------
				(time > time0 && time2 > time1 && time1 > time) // ------time0-- time------time1-----time2-------
				) {
					return true;
				}
				return false;
			}).collect(Collectors.toList());
			if (collect.size() > 0) {
				TRicheng tRicheng2 = collect.get(0);
				throw new BusinessException(
						"当前日程与已与" + tRicheng2.getCreateBy() + "创建的：" + tRicheng2.getContent() + "冲突！是否继续添加");
			}
		}

		tRicheng.setCreateBy(ShiroUtils.getLoginName());

		return tRichengMapper.insertTRicheng(tRicheng);
	}

	/**
	 * 修改日程管理
	 * 
	 * @param tRicheng 日程管理
	 * @return 结果
	 */
	@Override
	public int updateTRicheng(TRicheng tRicheng) {
		return tRichengMapper.updateTRicheng(tRicheng);
	}

	/**
	 * 删除日程管理对象
	 * 
	 * @param ids 需要删除的数据ID
	 * @return 结果
	 */
	@Override
	public int deleteTRichengByIds(String ids) {
		return tRichengMapper.deleteTRichengByIds(Convert.toStrArray(ids));
	}

	/**
	 * 删除日程管理信息
	 * 
	 * @param id 日程管理ID
	 * @return 结果
	 */
	@Override
	public int deleteTRichengById(Long id) {
		return tRichengMapper.deleteTRichengById(id);
	}
}
