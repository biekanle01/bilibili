import { createBrowserRouter } from 'react-router-dom'
import AdminRouteGuard from '@/components/admin/AdminRouteGuard'
import SuperAdminRouteGuard from '@/components/admin/SuperAdminRouteGuard'
import AdminLayout from '@/layouts/AdminLayout'
import RootLayout from '@/layouts/RootLayout'
import AdminAdministratorsPage from '@/pages/admin/AdminAdministratorsPage'
import AdminCommentDetailPage from '@/pages/admin/AdminCommentDetailPage'
import AdminCommentsPage from '@/pages/admin/AdminCommentsPage'
import AdminDashboardPage from '@/pages/admin/AdminDashboardPage'
import AdminDanmakuReportDetailPage from '@/pages/admin/AdminDanmakuReportDetailPage'
import AdminDanmakuReportsPage from '@/pages/admin/AdminDanmakuReportsPage'
import AdminVideoDetailPage from '@/pages/admin/AdminVideoDetailPage'
import AdminVideosPage from '@/pages/admin/AdminVideosPage'
import AdminUserDetailPage from '@/pages/admin/AdminUserDetailPage'
import AdminUsersPage from '@/pages/admin/AdminUsersPage'
import FavoritesPage from '@/pages/FavoritesPage'
import HistoryPage from '@/pages/HistoryPage'
import HomePage from '@/pages/HomePage'
import LoginPage from '@/pages/LoginPage'
import MySubmissionsPage from '@/pages/MySubmissionsPage'
import NotificationsPage from '@/pages/NotificationsPage'
import NotFoundPage from '@/pages/NotFoundPage'
import PasswordResetPage from '@/pages/PasswordResetPage'
import ProfilePage from '@/pages/ProfilePage'
import RelationshipListPage from '@/pages/RelationshipListPage'
import SearchPage from '@/pages/SearchPage'
import SessionsPage from '@/pages/SessionsPage'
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
      { path: 'password-reset', element: <PasswordResetPage /> },
      { path: 'profile', element: <ProfilePage /> },
      { path: 'settings/sessions', element: <SessionsPage /> },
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
              { path: 'users', element: <AdminUsersPage /> },
              { path: 'users/:id', element: <AdminUserDetailPage /> },
              { path: 'videos', element: <AdminVideosPage /> },
              { path: 'videos/:id', element: <AdminVideoDetailPage /> },
              { path: 'comments', element: <AdminCommentsPage /> },
              { path: 'comments/:id', element: <AdminCommentDetailPage /> },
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
