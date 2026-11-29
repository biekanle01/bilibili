import { useEffect, useMemo, useRef, useState } from 'react'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { useQueryClient } from '@tanstack/react-query'
import { AlertCircle, Bookmark, RotateCcw } from 'lucide-react'
import {
  getGetVideoFavoriteStatusQueryKey,
  getListMyFavoritesQueryKey,
  useListMyFavorites,
  useMoveFavoriteVideo,
  useUnfavoriteVideo,
} from '@/api/generated/favorite/favorite'
import {
  useCreateFavoriteFolder,
  useDeleteFavoriteFolder,
  useListFavoriteFolderVideos,
  useListFavoriteFolders,
  useUpdateFavoriteFolder,
} from '@/api/generated/favorite-folder/favorite-folder'
import type { FavoriteFolderVO } from '@/api/generated/model'
import FavoriteFolderFormDialog from '@/components/favorite/FavoriteFolderFormDialog'
import FavoriteFolderSidebar from '@/components/favorite/FavoriteFolderSidebar'
import VideoCard from '@/components/video/VideoCard'
import VideoGridSkeleton from '@/components/video/VideoGridSkeleton'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import {
  AlertDialog,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
  AlertDialogCancel,
} from '@/components/ui/alert-dialog'
import { Button } from '@/components/ui/button'
import {
  Pagination,
  PaginationContent,
  PaginationItem,
  PaginationLink,
  PaginationNext,
  PaginationPrevious,
} from '@/components/ui/pagination'
import {
  Select,
  SelectContent,
  SelectGroup,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select'
import { useAuth } from '@/contexts/AuthContext'
import { ApiError } from '@/lib/axios'
import { getToken } from '@/lib/auth-token'
import {
  FAVORITE_PAGE_SIZE,
  favoriteLoginPath,
  parseFavoritePage,
} from '@/lib/favorite-state'
import {
  movableFolders,
  parseFavoriteFolderId,
  resolveSelectedFolderId,
} from '@/lib/favorite-folder'

type FolderDialogState =
  | { mode: 'create' }
  | { mode: 'rename'; folder: FavoriteFolderVO }
  | null

export default function FavoritesPage() {
  const { status } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const queryClient = useQueryClient()
  const restoringSeenRef = useRef(status !== 'ANONYMOUS')
  const [searchParams, setSearchParams] = useSearchParams()
  const page = parseFavoritePage(searchParams.get('page'))
  const requestedFolderId = parseFavoriteFolderId(searchParams.get('folderId'))
  const [actionError, setActionError] = useState<string | null>(null)
  const [folderDialog, setFolderDialog] = useState<FolderDialogState>(null)
  const [deleteTarget, setDeleteTarget] = useState<FavoriteFolderVO | null>(null)

  const authenticated = status === 'AUTHENTICATED'
  const foldersQuery = useListFavoriteFolders({
    query: { enabled: authenticated, staleTime: 15_000 },
  })
  const folders = useMemo(() => foldersQuery.data ?? [], [foldersQuery.data])
  const selectedFolderId = resolveSelectedFolderId(requestedFolderId, folders)
  const selectedFolder = folders.find((folder) => folder.id === selectedFolderId) ?? null
  const isDefaultFolder = selectedFolder?.isDefault ?? false

  const defaultFavorites = useListMyFavorites(
    { page, size: FAVORITE_PAGE_SIZE },
    {
      query: {
        enabled: authenticated && Boolean(selectedFolder) && isDefaultFolder,
        staleTime: 15_000,
      },
    },
  )
  const folderFavorites = useListFavoriteFolderVideos(
    Number(selectedFolderId ?? 0),
    { page, size: FAVORITE_PAGE_SIZE },
    {
      query: {
        enabled: authenticated && Boolean(selectedFolder) && !isDefaultFolder,
        staleTime: 15_000,
      },
    },
  )
  const activeQuery = isDefaultFolder ? defaultFavorites : folderFavorites

  const unfavorite = useUnfavoriteVideo()
  const moveFavorite = useMoveFavoriteVideo()
  const createFolder = useCreateFavoriteFolder()
  const renameFolder = useUpdateFavoriteFolder()
  const deleteFolder = useDeleteFavoriteFolder()

  useEffect(() => {
    if (status !== 'ANONYMOUS') {
      restoringSeenRef.current = true
      return
    }
    if (getToken() && !restoringSeenRef.current) {
      return
    }
    navigate(favoriteLoginPath(location.pathname, location.search), { replace: true })
  }, [status, location.pathname, location.search, navigate])

  const invalidateFolderQueries = () => {
    void queryClient.invalidateQueries({
      predicate: (query) => {
        const key = query.queryKey[0]
        return typeof key === 'string' && key.startsWith('/users/me/favorite-folders')
      },
    })
    void queryClient.invalidateQueries({ queryKey: getListMyFavoritesQueryKey() })
  }

  const selectFolder = (folderId: string) => {
    const defaultFolderId = folders.find((folder) => folder.isDefault)?.id
    setSearchParams(folderId === defaultFolderId ? {} : { folderId })
    window.scrollTo({ top: 0, behavior: 'smooth' })
  }

  const total = activeQuery.data?.total ?? 0
  const totalPages = Math.max(1, Math.ceil(total / FAVORITE_PAGE_SIZE))
  const videos = activeQuery.data?.list ?? []

  const pageNumbers = useMemo(() => {
    const numbers: number[] = []
    const start = Math.max(1, Math.min(page - 2, totalPages - 4))
    const end = Math.min(totalPages, start + 4)
    for (let current = start; current <= end; current += 1) {
      numbers.push(current)
    }
    return numbers
  }, [page, totalPages])

  const goToPage = (target: number) => {
    const next = Math.min(Math.max(target, 1), totalPages)
    const params: Record<string, string> = {}
    if (selectedFolderId && !isDefaultFolder) {
      params.folderId = selectedFolderId
    }
    if (next > 1) {
      params.page = String(next)
    }
    setSearchParams(params)
    window.scrollTo({ top: 0, behavior: 'smooth' })
  }

  const handleRemove = (videoId: string | undefined) => {
    if (!videoId || unfavorite.isPending) {
      return
    }
    const numericId = Number(videoId)
    if (!Number.isInteger(numericId) || numericId <= 0) {
      return
    }
    setActionError(null)
    unfavorite.mutate(
      { videoId: numericId },
      {
        onSuccess: () => {
          invalidateFolderQueries()
          void queryClient.invalidateQueries({
            queryKey: getGetVideoFavoriteStatusQueryKey(numericId),
          })
        },
        onError: (mutationError) => {
          setActionError(
            mutationError instanceof ApiError ? mutationError.message : '取消收藏失败，请稍后重试',
          )
        },
      },
    )
  }

  const handleMove = (videoId: string | undefined, targetFolderId: string) => {
    if (!videoId || moveFavorite.isPending) {
      return
    }
    const numericId = Number(videoId)
    const numericFolderId = Number(targetFolderId)
    if (!Number.isInteger(numericId) || numericId <= 0) {
      return
    }
    if (!Number.isInteger(numericFolderId) || numericFolderId <= 0) {
      return
    }
    setActionError(null)
    moveFavorite.mutate(
      { videoId: numericId, data: { folderId: numericFolderId } },
      {
        onSuccess: () => {
          invalidateFolderQueries()
          void queryClient.invalidateQueries({
            queryKey: getGetVideoFavoriteStatusQueryKey(numericId),
          })
        },
        onError: (mutationError) => {
          setActionError(
            mutationError instanceof ApiError ? mutationError.message : '移动收藏失败，请稍后重试',
          )
        },
      },
    )
  }

  const handleDelete = async () => {
    if (!deleteTarget || deleteFolder.isPending) {
      return
    }
    setActionError(null)
    try {
      await deleteFolder.mutateAsync({ folderId: Number(deleteTarget.id) })
      if (selectedFolderId === deleteTarget.id) {
        setSearchParams({})
      }
      invalidateFolderQueries()
      setDeleteTarget(null)
    } catch (mutationError) {
      setActionError(
        mutationError instanceof ApiError ? mutationError.message : '删除收藏夹失败，请稍后重试',
      )
      setDeleteTarget(null)
    }
  }

  if (status === 'RESTORING' || status === 'ANONYMOUS' || (authenticated && foldersQuery.isPending)) {
    return (
      <div className="space-y-6">
        <div className="space-y-2">
          <div className="h-7 w-32 animate-pulse bg-muted" aria-hidden="true" />
          <div className="h-4 w-48 animate-pulse bg-muted" aria-hidden="true" />
        </div>
        <VideoGridSkeleton />
      </div>
    )
  }

  return (
    <div className="space-y-6">
      <div className="flex items-end justify-between border-b border-border pb-3">
        <h1 className="flex items-center gap-2 text-xl font-semibold">
          <Bookmark className="h-5 w-5" />
          我的收藏
        </h1>
        <span className="text-xs text-muted-foreground">共 {total} 个视频</span>
      </div>

      {actionError ? (
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>操作失败</AlertTitle>
          <AlertDescription>{actionError}</AlertDescription>
        </Alert>
      ) : null}

      {foldersQuery.isError ? (
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>收藏夹加载失败</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>
              {foldersQuery.error instanceof ApiError
                ? foldersQuery.error.message
                : '网络异常，请稍后重试'}
            </span>
            <Button
              variant="outline"
              size="sm"
              className="w-fit"
              onClick={() => void foldersQuery.refetch()}
            >
              <RotateCcw /> 重试
            </Button>
          </AlertDescription>
        </Alert>
      ) : null}

      <div className="grid gap-6 md:grid-cols-[220px_minmax(0,1fr)] md:items-start">
        <FavoriteFolderSidebar
          folders={folders}
          selectedFolderId={selectedFolderId}
          loading={foldersQuery.isPending}
          onSelect={selectFolder}
          onCreate={() => setFolderDialog({ mode: 'create' })}
          onRename={(folder) => setFolderDialog({ mode: 'rename', folder })}
          onDelete={(folder) => setDeleteTarget(folder)}
        />

        <div className="min-w-0 space-y-4">
          <div className="flex items-baseline justify-between gap-3">
            <h2 className="truncate text-base font-medium">
              {selectedFolder?.name ?? '收藏夹'}
            </h2>
            {selectedFolder ? (
              <span className="shrink-0 text-xs text-muted-foreground">
                {selectedFolder.videoCount} 个视频
              </span>
            ) : null}
          </div>

          {selectedFolder && activeQuery.isError ? (
            <Alert variant="destructive">
              <AlertCircle />
              <AlertTitle>收藏列表加载失败</AlertTitle>
              <AlertDescription className="flex flex-col gap-3">
                <span>
                  {activeQuery.error instanceof ApiError
                    ? activeQuery.error.message
                    : '网络异常，请稍后重试'}
                </span>
                <Button
                  variant="outline"
                  size="sm"
                  className="w-fit"
                  onClick={() => void activeQuery.refetch()}
                >
                  <RotateCcw /> 重试
                </Button>
              </AlertDescription>
            </Alert>
          ) : null}

          {selectedFolder && activeQuery.isPending ? <VideoGridSkeleton /> : null}

          {selectedFolder && !activeQuery.isError && !activeQuery.isPending && videos.length === 0 ? (
            <Alert>
              <AlertTitle>
                {isDefaultFolder ? '还没有收藏视频' : `「${selectedFolder.name}」还没有视频`}
              </AlertTitle>
              <AlertDescription className="flex flex-col gap-3">
                <span>
                  {isDefaultFolder
                    ? '在视频详情页点击收藏，喜欢的视频会出现在这里。'
                    : '在收藏时选择这个收藏夹，或从其他收藏夹移动视频过来。'}
                </span>
                <Button asChild variant="outline" size="sm" className="w-fit">
                  <Link to="/">去逛逛</Link>
                </Button>
              </AlertDescription>
            </Alert>
          ) : null}

          {selectedFolder && !activeQuery.isError && videos.length > 0 ? (
            <div className="grid grid-cols-2 gap-x-4 gap-y-6 lg:grid-cols-4">
              {videos.map((video, index) => {
                const targets = movableFolders(folders, selectedFolderId)
                return (
                  <div key={video.id ?? index} className="space-y-2">
                    <VideoCard video={video} />
                    <div className="flex flex-col gap-1">
                      <Button
                        type="button"
                        variant="ghost"
                        size="xs"
                        className="w-fit text-muted-foreground"
                        disabled={unfavorite.isPending}
                        onClick={() => handleRemove(video.id)}
                      >
                        取消收藏
                      </Button>
                      {targets.length > 0 ? (
                        <Select
                          value=""
                          disabled={moveFavorite.isPending}
                          onValueChange={(value) => handleMove(video.id, value)}
                        >
                          <SelectTrigger size="sm" className="w-full" aria-label="移动到收藏夹">
                            <SelectValue placeholder="移动到…" />
                          </SelectTrigger>
                          <SelectContent>
                            <SelectGroup>
                              {targets.map((folder) => (
                                <SelectItem key={folder.id} value={folder.id}>
                                  {folder.name}
                                </SelectItem>
                              ))}
                            </SelectGroup>
                          </SelectContent>
                        </Select>
                      ) : null}
                    </div>
                  </div>
                )
              })}
            </div>
          ) : null}

          {selectedFolder && !activeQuery.isError && totalPages > 1 ? (
            <Pagination>
              <PaginationContent>
                <PaginationItem>
                  <PaginationPrevious
                    href="#"
                    text="上一页"
                    aria-disabled={page <= 1}
                    className={page <= 1 ? 'pointer-events-none opacity-50' : undefined}
                    onClick={(event) => {
                      event.preventDefault()
                      if (page > 1) goToPage(page - 1)
                    }}
                  />
                </PaginationItem>
                {pageNumbers.map((number) => (
                  <PaginationItem key={number}>
                    <PaginationLink
                      href="#"
                      isActive={number === page}
                      onClick={(event) => {
                        event.preventDefault()
                        goToPage(number)
                      }}
                    >
                      {number}
                    </PaginationLink>
                  </PaginationItem>
                ))}
                <PaginationItem>
                  <PaginationNext
                    href="#"
                    text="下一页"
                    aria-disabled={page >= totalPages}
                    className={page >= totalPages ? 'pointer-events-none opacity-50' : undefined}
                    onClick={(event) => {
                      event.preventDefault()
                      if (page < totalPages) goToPage(page + 1)
                    }}
                  />
                </PaginationItem>
              </PaginationContent>
            </Pagination>
          ) : null}
        </div>
      </div>

      {folderDialog ? (
        <FavoriteFolderFormDialog
          key={folderDialog.mode === 'create' ? 'create' : folderDialog.folder.id}
          title={folderDialog.mode === 'create' ? '新建收藏夹' : '重命名收藏夹'}
          description={
            folderDialog.mode === 'create'
              ? '创建后可在收藏或移动视频时选择该收藏夹。'
              : '修改名称不会影响收藏夹内的视频。'
          }
          submitLabel={folderDialog.mode === 'create' ? '创建' : '保存'}
          initialName={folderDialog.mode === 'rename' ? folderDialog.folder.name : ''}
          onClose={() => setFolderDialog(null)}
          onSubmit={async (name) => {
            if (folderDialog.mode === 'create') {
              const created = await createFolder.mutateAsync({ data: { name } })
              invalidateFolderQueries()
              selectFolder(created.id)
            } else {
              await renameFolder.mutateAsync({
                folderId: Number(folderDialog.folder.id),
                data: { name },
              })
              invalidateFolderQueries()
            }
          }}
        />
      ) : null}

      <AlertDialog
        open={deleteTarget !== null}
        onOpenChange={(open) => {
          if (!open && !deleteFolder.isPending) {
            setDeleteTarget(null)
          }
        }}
      >
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>删除收藏夹「{deleteTarget?.name}」？</AlertDialogTitle>
            <AlertDialogDescription>
              删除后，该收藏夹内的视频会移动到默认收藏夹，不会取消收藏。
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={deleteFolder.isPending}>取消</AlertDialogCancel>
            <Button
              type="button"
              variant="destructive"
              disabled={deleteFolder.isPending}
              onClick={() => void handleDelete()}
            >
              {deleteFolder.isPending ? '删除中…' : '删除'}
            </Button>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  )
}
