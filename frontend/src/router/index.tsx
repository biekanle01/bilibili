import { createBrowserRouter } from 'react-router-dom'
import AdminRouteGuard from '@/components/admin/AdminRouteGuard'
import SuperAdminRouteGuard from '@/components/admin/SuperAdminRouteGuard'
import AdminLayout from '@/layouts/AdminLayout'
import RootLayout from '@/layouts/RootLayout'
import AdminAdministratorsPage from '@/pages/admin/AdminAdministratorsPage'
import AdminDashboardPage from '@/pages/admin/AdminDashboardPage'
import AdminDanmakuReportDetailPage from '@/pages/admin/AdminDanmakuReportDetailPage'
import AdminDanmakuReportsPage from '@/pages/admin/AdminDanmakuReportsPage'
import AdminPlaceholderPage from '@/pages/admin/AdminPlaceholderPage'
import AdminVideoDetailPage from '@/pages/admin/AdminVideoDetailPage'
import AdminVideosPage from '@/pages/admin/AdminVideosPage'
import FavoritesPage from '@/pages/FavoritesPage'
import HistoryPage from '@/pages/HistoryPage'
import HomePage from '@/pages/HomePage'
import LoginPage from '@/pages/LoginPage'
import MySubmissionsPage from '@/pages/MySubmissionsPage'
import NotificationsPage from '@/pages/NotificationsPage'
import NotFoundPage from '@/pages/NotFoundPage'
import ProfilePage from '@/pages/ProfilePage'
import RelationshipListPage from '@/pages/RelationshipListPage'
import SearchPage from '@/pages/SearchPage'
import SpacePage from '@/pages/SpacePage'
import UploadPage from '@/pages/UploadPage'
import UserRelationsPage from '@/pages/UserRelationsPage'
import VideoDetailPage from '@/pages/VideoDetailPage'

export const router = createBrowserRouter([
  {
    path: '/',
    element: <RootLayout />,
    children: [
      { index: true, element: <HomePage /> },
      { path: 'video/:id', element: <VideoDetailPage /> },
      { path: 'space/:userId', element: <SpacePage /> },
      { path: 'following', element: <UserRelationsPage mode="following" /> },
      { path: 'followers', element: <UserRelationsPage mode="followers" /> },
      { path: 'blocked', element: <RelationshipListPage mode="blocked" /> },
      { path: 'muted', element: <RelationshipListPage mode="muted" /> },
      { path: 'search', element: <SearchPage /> },
      { path: 'login', element: <LoginPage /> },
      { path: 'profile', element: <ProfilePage /> },
      { path: 'favorites', element: <FavoritesPage /> },
      { path: 'notifications', element: <NotificationsPage /> },
      { path: 'history', element: <HistoryPage /> },
      { path: 'upload', element: <UploadPage /> },
      {
        path: 'admin',
        element: <AdminRouteGuard />,
        children: [
          {
            element: <AdminLayout />,
            children: [
              { index: true, element: <AdminDashboardPage /> },
              {
                path: 'users',
                element: (
                  <AdminPlaceholderPage
                    title="用户管理"
                    description="用户检索、详情、封禁与解封"
                    features={['用户搜索与筛选', '用户详情与行为概览', '封禁与解封', '管理员操作记录']}
                  />
                ),
              },
              { path: 'videos', element: <AdminVideosPage /> },
              { path: 'videos/:id', element: <AdminVideoDetailPage /> },
              {
                path: 'interactions',
                element: (
                  <AdminPlaceholderPage
                    title="评论与弹幕管理"
                    description="内容检索与违规内容处理"
                    features={['评论与弹幕内容检索', '违规内容处理', '视频维度定位', '管理员操作记录']}
                  />
                ),
              },
              { path: 'danmaku-reports', element: <AdminDanmakuReportsPage /> },
              { path: 'danmaku-reports/:id', element: <AdminDanmakuReportDetailPage /> },
              {
                path: 'administrators',
                element: (
                  <SuperAdminRouteGuard>
                    <AdminAdministratorsPage />
                  </SuperAdminRouteGuard>
                ),
              },
            ],
          },
        ],
      },
      { path: 'submissions', element: <MySubmissionsPage /> },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
])

export default router
