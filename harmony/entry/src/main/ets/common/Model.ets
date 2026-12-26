/** 与本服务端字段一一对应的数据模型（只列客户端用到的字段） */

export interface MemberCard {
  id: number;
  name: string;
  nickname: string;
  unitPath: string;
  posts: string[];
  online: boolean;
}

export interface FeedItem {
  id: number;
  title: string;
  body: string;
  category: string;
  level: string;
  status: string;
  needVote: boolean;
  startAt: string;
  endAt: string;
  createdBy: number;
  creatorName: string;
}

export interface FeedOption {
  id: number;
  label: string;
  count: number;
}

export interface FeedOpinion {
  id: number;
  memberId: number;
  memberName: string;
  text: string;
  createdAt: string;
}

export interface FeedDetail {
  id: number;
  title: string;
  body: string;
  category: string;
  status: string;
  disclaimer: string;
  options: FeedOption[];
  opinions: FeedOpinion[];
  myOptionId: number;
  totalVotes: number;
}

export interface SessionItem {
  id: number;
  name: string;
  kind: string;
  state: string;
  locked: boolean;
  channelId: number;
  lastText: string;
  lastAt: string;
  unread: number;
}

export interface ChatMsg {
  id: number;
  channelId: number;
  senderId: number;
  msgType: string;
  content: string;
  deleted: boolean;
  deletedReason: string;
  deletedBy: string;
  ts: string;
}

export interface AlertItem {
  id: number;
  kind: string;
  title: string;
  body: string;
  active: boolean;
}

export interface MyBan {
  id: number;
  kind: string;
  reason: string;
  untilAt: string;
}

export interface ModerationState {
  canSpeakBroadcast: boolean;
  canSpeakAll: boolean;
  canStartSession: boolean;
  bans: MyBan[];
  policy: string;
}

export interface LoginStatus {
  status: string;
  token?: string;
  memberId?: number;
  msg?: string;
}
