import test from 'node:test'
import assert from 'node:assert/strict'
import { cue, dateIssue, schedule } from '../frontend/src/curation.js'
function next(status, role='CURATOR', counts={}, extra={}) {
  return cue({show:{status,coverUrl:'/api/public/media/8',openingDate:'2027-01-02',closingDate:'2027-01-05'},role,counts,ready:{ready:false,blockers:[]},today:'2027-01-02',...extra})
}
test('入场到归还不超过一年，校验顺序与跨年',()=>{
 assert.equal(schedule('2026-12-30',7).closingDate,'2027-01-05')
 assert.equal(dateIssue(schedule('2026-12-17',1)),'')
 assert.ok(dateIssue({...schedule('2026-12-17',1),openingDate:'2026-12-19'}))
 assert.ok(dateIssue({...schedule('2026-12-17',1),returnDueDate:'2028-01-01'}))
})
test('先补封面，开放征集后才邀请',()=>{
 assert.equal(next('DRAFT','CURATOR',{},{show:{status:'DRAFT',needsCover:true}}).to,'edit')
 assert.equal(next('DRAFT','CURATOR',{},{show:{status:'DRAFT',coverUrl:null}}).to,'PUBLISH')
 assert.equal(next('DRAFT').to,'PUBLISH')
 assert.equal(next('COLLECTING').to,'invite')
})
test('审批、展位、接收与异常按实际单据定位',()=>{
 assert.equal(next('COLLECTING','CURATOR',{SUBMITTED:2}).filter,'SUBMITTED')
 assert.equal(next('COLLECTING','CURATOR',{APPROVED:1},{ready:{blockers:[{loanId:'7',target:'PLAN'}]}}).to,'plan')
 assert.equal(next('COLLECTING','STAFF',{APPROVED:1}).filter,'APPROVED')
 assert.equal(next('ON_DISPLAY','CURATOR',{EXCEPTION:1}).filter,'EXCEPTION')
})
test('开幕检查、日期与结束状态不可跳过',()=>{
 assert.equal(next('COLLECTING','CURATOR',{INSTALLED:2},{ready:{ready:true}}).to,'MARK_READY')
 assert.equal(next('READY','CURATOR',{INSTALLED:1},{ready:{ready:true},today:'2026-12-17'}).to,'readiness')
 assert.equal(next('READY','CURATOR',{INSTALLED:1},{ready:{ready:true}}).to,'START')
 assert.equal(next('DISMANTLING','CURATOR',{RETURN_PENDING:1}).filter,'RETURN_PENDING')
 assert.equal(next('DISMANTLING','CURATOR',{RETURNED:1}).to,'END')
})
test('非策展人不显示发布、就绪、开展、结束等管理动作',()=>{
 for(const role of ['STAFF','PROVIDER','ADMIN'])for(const s of ['DRAFT','COLLECTING','READY','ON_DISPLAY','DISMANTLING','ENDED','CANCELLED']){
   assert.ok(!['PUBLISH','MARK_READY','START','END','START_DISMANTLING'].includes(next(s,role,{},{ready:{ready:true}}).to))
 }
 assert.equal(next('COLLECTING','PROVIDER').to,'apply')
})
