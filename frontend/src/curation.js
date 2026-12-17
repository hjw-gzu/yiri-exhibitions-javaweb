// 中国区排期只比较自然日，避免浏览器时区和夏令时改变展期。
export function schedule(day, length) {
  const last = new Date(day + 'T00:00:00Z');
  last.setUTCDate(last.getUTCDate() + length - 1);
  const end = last.toISOString().slice(0, 10);
  return {entryDate:day, openingDate:day, closingDate:end, returnDueDate:end};
}
export function dateIssue({entryDate:a, openingDate:b, closingDate:c, returnDueDate:d}) {
  if (!a || !b || !c || !d) return '请填写入场、开幕、闭展和归还日期。';
  if (b < a) return '开幕不能早于入场，请调整开幕日期。';
  if (c < b) return '闭展不能早于开幕，请调整闭展日期。';
  if (d < c) return '请把归还期限设在闭展当天或之后。';
  const year = +a.slice(0,4) + 1;
  const max = year + (a.endsWith('02-29') ? '-02-28' : a.slice(4));
  return d > max ? '从入场到归还最长一年，请缩短日期范围。' : '';
}

// 全量统计决定优先级，不能用当前借展分页推断整场进度。导航不直接写业务状态。
export function cue({show, role, counts:n, ready, today}) {
  const curator = role === 'CURATOR', staff = role === 'STAFF', provider = role === 'PROVIDER';
  const tip=(step,title,text,button,to='loans',filter='')=>({step,title,text,button,to,filter});
  const s=show.status;
  if (s==='CANCELLED') return tip(-1,'展览已取消','借展记录仍可查阅。','查看记录');
  if (s==='ENDED') return tip(5,'这场展览已结束','核对每件实物的归还记录，按需导出清单。','查看归还记录','loans','RETURNED');
  if (n.EXCEPTION) return tip(s==='DISMANTLING'?4:s==='ON_DISPLAY'?3:2,'先处理异常','打开异常单，查看物况、处置记录与复核进度。','查看异常 '+n.EXCEPTION+' 单','loans','EXCEPTION');
  if (role==='ADMIN') return tip(null,'核对场地与借展档案','这里可查询单据和布展情况，展览由策展人推进。','查看借展记录');
  if (provider) {
    if(n.RETURN_PENDING) return tip(null,'核对退回实物','检查出场照片与实际物况，一致后再确认收件。','去核对','loans','RETURN_PENDING');
    if(s==='COLLECTING') return tip(null,'选择参展实物','每件实物单独申请。还没有实物？先到「作品与实物」登记。','填写申请','apply');
    return tip(null,'跟进我的借展','每笔借展的进度、交接与物况都保存在单据中。','查看我的记录');
  }
  if (s==='DRAFT' && curator) return show.needsCover!==true
    ? tip(0,'开放作品征集','草稿封面仅在发布后公开。确认封面和展期后，开放参展申请。','开放征集','PUBLISH')
    : tip(0,'先补一张展览封面','草稿仅供内部筹备。添加封面并核对场地后，即可开放征集。','补充封面','edit');
  if(s==='DISMANTLING') {
    if (n.RETURN_PENDING) return tip(4,'等待物主签收','提供者核对实物与出场照片后，才能完成归还。','查看待签收','loans','RETURN_PENDING');
    if (n.INSTALLED || n.ON_DISPLAY || n.RECEIVED || n.APPROVED || n.SUBMITTED)
      return tip(4,'撤下展品，办理归还','逐件检查物况并上传交接照片，交由物主签收。','查看未归还','loans',['ON_DISPLAY','INSTALLED','RECEIVED','APPROVED','SUBMITTED'].find(k=>n[k]));
    if(curator) return tip(4,'核对归还并结展','确认交接与异常均已完成，再结束本场展览。','结束展览','END');
  }
  if (s==='ON_DISPLAY' && curator)
    return tip(3,'展览正在进行','保持展品交接记录。展期结束后，先确认现场可以撤展。','准备撤展','START_DISMANTLING');
  if (s==='COLLECTING' || s==='READY') {
    if(curator && n.SUBMITTED) return tip(1,'有 '+n.SUBMITTED+' 份申请待审','打开借展单核对作品和借期。批准后再安排展位。','去审批','loans','SUBMITTED');
    const gap=ready?.blockers?.find(b=>b.target==='PLAN' && b.loanId);
    if (curator && gap) return {...tip(2,'安排展位与展签',gap.title+' · '+gap.reason+'。保存方案后，现场仍需确认安装。','去布展','plan'),loanId:gap.loanId};
    if (n.APPROVED) return tip(2,'登记入场接收','收到实物后，核对物况并上传入场照片。','查看待接收','loans','APPROVED');
    if (n.RECEIVED) return tip(2,'确认实物安装','按布展图找到展位，实际安装后在单据中确认。','查看待安装','loans','RECEIVED');
    if(curator && ready?.ready && s==='COLLECTING') return tip(2,'开幕检查已通过','核对安装与展签，标记就绪后在展期内正式开展。','标记就绪','MARK_READY');
    if(curator && ready?.ready && s==='READY') {
      if (today < show.openingDate || today > show.closingDate)
        return tip(3,'今天不在展期内','可开展日期为 '+show.openingDate+' 至 '+show.closingDate+'。','查看开幕检查','readiness');
      return tip(3,'可以正式开展了','确认现场就绪。开展后，已安装的实物将同步进入展出状态。','正式开展','START');
    }
    if (curator && s==='COLLECTING' && !n.INSTALLED && !n.RETURN_PENDING && !n.ON_DISPLAY)
      return tip(1,'邀请作品提供者参展','分享征集海报，提供者登录后选择实物申请。收到申请后在这里审批。','制作邀请函','invite');
    if (ready) return tip(2,'核对开幕条件','根据开幕检查逐项处理，实际安装后再复核。','查看开幕检查','readiness');
  }
  return tip(null, staff?'核对现场交接':'查看本展进度','从借展记录进入单据，按当前保管状态办理交接。','查看借展记录');
}
